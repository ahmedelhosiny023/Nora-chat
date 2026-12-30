package com.manzouma.app.voice

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The live loop without a microphone: the turn-taking is the feature, so it is what is tested.
 * A fake ear and a fake voice stand in for the phone's own, and every rule in his words gets a
 * test: she never talks over him, one turn at a time, silence answers nothing.
 */
class LiveTalkTest {

    private class FakeEars : LiveTalk.Ears {
        var started = 0
        var stopped = 0
        var onHeard: ((String) -> Unit)? = null
        override fun start(onHeard: (String) -> Unit) {
            started++
            this.onHeard = onHeard
        }
        override fun stop() {
            stopped++
        }
        fun say(text: String) {
            onHeard?.invoke(text)
        }
    }

    @Test
    fun aPhraseGoesToAnAnswerThenOutLoudThenBackToListening() = runBlocking {
        val heard = ArrayList<String>()
        val spoken = ArrayList<String>()
        val talk = LiveTalk(
            scope = this,
            speak = { spoken.add(it) },
            answer = { q -> heard.add(q); "answer to " + q }
        )
        val ears = FakeEars()
        talk.begin(ears)
        assertEquals(LiveTalk.State.LISTENING, talk.state)
        assertEquals(1, ears.started)

        talk.onHeard("إزاي حالك")
        assertEquals(listOf("إزاي حالك"), heard)
        assertEquals(listOf("answer to إزاي حالك"), spoken)
        assertEquals(LiveTalk.State.LISTENING, talk.state)
        assertEquals("إزاي حالك", talk.lastHeard)
        assertEquals("answer to إزاي حالك", talk.lastSaid)
    }

    @Test
    fun silenceIsNotATurn() = runBlocking {
        var answers = 0
        val talk = LiveTalk(scope = this, speak = { }, answer = { answers++; "x" })
        talk.begin(FakeEars())
        talk.onHeard("   ")
        talk.onHeard("")
        assertEquals(0, answers)
        assertEquals(LiveTalk.State.LISTENING, talk.state)
    }

    @Test
    fun endClosesTheEarsAndStopsHerVoice() = runBlocking {
        var stoppedVoice = 0
        val talk = LiveTalk(scope = this, speak = { }, answer = { "x" }, stopSpeaking = { stoppedVoice++ })
        val ears = FakeEars()
        talk.begin(ears)
        val said = talk.end()
        assertEquals(1, ears.stopped)
        assertFalse(talk.running)
        assertEquals(LiveTalk.State.IDLE, talk.state)
        assertTrue(said.en.contains("stopped"))
        assertTrue(stoppedVoice >= 1)
    }

    @Test
    fun speakingOverHerStopsHerAndBecomesTheNextTurn() = runBlocking {
        val answers = ArrayList<String>()
        val gate = CompletableDeferred<Unit>()
        var stoppedVoice = 0
        lateinit var talk: LiveTalk
        talk = LiveTalk(
            scope = this,
            speak = { reply ->
                if (reply == "first") gate.await()
            },
            answer = { q -> answers.add(q); if (q == "one") "first" else "second" },
            stopSpeaking = { stoppedVoice++ }
        )
        talk.begin(FakeEars())

        val first = launch { talk.onHeard("one") }
        // Wait until she is actually speaking, then talk over her.
        var guard = 0
        while (talk.state != LiveTalk.State.SPEAKING && guard++ < 20_000) yield()
        assertEquals(LiveTalk.State.SPEAKING, talk.state)
        talk.onHeard("two")
        assertEquals(LiveTalk.State.LISTENING, talk.state)
        assertTrue(stoppedVoice >= 1)
        gate.complete(Unit)
        first.join()
        // Her first answer finished, and the phrase he said over her was answered next.
        assertTrue(answers.contains("two"))
        assertTrue(answers.size >= 2)
    }

    @Test
    fun twoPhrasesWhileThinkingKeepTheNewest() = runBlocking {
        val answers = ArrayList<String>()
        val gate = CompletableDeferred<Unit>()
        val talk = LiveTalk(
            scope = this,
            speak = { },
            answer = { q ->
                answers.add(q)
                if (q == "first") gate.await()
                "ok"
            }
        )
        talk.begin(FakeEars())
        val first = launch { talk.onHeard("first") }
        var guard = 0
        while (talk.state != LiveTalk.State.THINKING && guard++ < 20_000) yield()
        assertEquals(LiveTalk.State.THINKING, talk.state)
        talk.onHeard("second")
        talk.onHeard("third")
        gate.complete(Unit)
        first.join()
        assertTrue(answers.contains("first"))
        assertTrue(answers.contains("third"))
        assertFalse(answers.contains("second"))
    }

    @Test
    fun beginTwiceSaysSoInsteadOfOpeningTwoLoops() = runBlocking {
        val talk = LiveTalk(scope = this, speak = { }, answer = { "x" })
        val ears = FakeEars()
        talk.begin(ears)
        val second = talk.begin(FakeEars())
        assertEquals(1, ears.started)
        assertTrue(second.en.contains("already"))
    }
}
