package com.manzouma.app.voice

import com.manzouma.app.data.BiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Talking with her live (plan item 102): he speaks, she answers out loud, and the next thing he
 * says goes straight in — no record button, no stop, no waiting for a send.
 *
 * The hearing and the speaking are the phone's own: Android's speech recogniser for his voice,
 * the local voice model for hers. Both are plugged in from outside, so the turn-taking itself
 * can be tested without a microphone: the rule below is the whole feature.
 *
 * The rules, in his terms:
 *  - she never talks over him. If he starts while she is speaking, she stops and listens.
 *  - one turn at a time. A phrase that arrives while she is thinking is kept as the next thing
 *    to answer, not thrown away and not run twice.
 *  - silence ends it. Nothing heard means nothing to answer, and the loop stays where it is
 *    instead of inventing a turn.
 */
class LiveTalk(
    private val scope: CoroutineScope,
    private val speak: suspend (String) -> Unit,
    private val answer: suspend (String) -> String,
    private val stopSpeaking: () -> Unit = {}
) {

    /** What the phone's own recogniser hands back, and what it needs to start and stop. */
    interface Ears {
        fun start(onHeard: (String) -> Unit)
        fun stop()
    }

    enum class State { IDLE, LISTENING, THINKING, SPEAKING }

    var state: State = State.IDLE
        private set

    /** What he last said, and what she last answered, for the page to show. */
    var lastHeard: String = ""
        private set
    var lastSaid: String = ""
        private set

    private var ears: Ears? = null
    private val gate = Mutex()
    private var pending: String? = null
    private var turns = 0

    val running: Boolean get() = state != State.IDLE

    /** Starts the loop: the ears open and stay open between turns. */
    fun begin(listener: Ears): BiText {
        if (running) {
            return BiText("إحنا بنتكلم أصلاً. لو خلصت قول «سلام».", "We are already talking. Say stop when you are done.")
        }
        ears = listener
        state = State.LISTENING
        turns = 0
        listener.start { heard -> scope.launch { onHeard(heard) } }
        return BiText("سامعك. اتكلم وأنا برد عليك.", "I am listening. Talk and I answer.")
    }

    /** Ends the loop and closes the ears. */
    fun end(): BiText {
        if (!running) return BiText("إحنا مش بنتكلم دلوقتي.", "We are not talking right now.")
        ears?.stop()
        ears = null
        state = State.IDLE
        stopSpeaking()
        pending = null
        return BiText("قفلت المكالمة. أي وقت تحب نكمل، ناديني.", "I stopped. Call me when you want to talk again.")
    }

    /**
     * One thing he said. Called by the recogniser; safe to call from any thread.
     * Returns at once when she is busy, and the phrase is kept for the next turn.
     */
    suspend fun onHeard(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        lastHeard = clean
        gate.withLock {
            when (state) {
                State.IDLE -> return
                State.SPEAKING -> {
                    // He spoke over her: she stops, and this phrase is the next turn.
                    stopSpeaking()
                    pending = clean
                    state = State.LISTENING
                    return
                }
                State.THINKING -> {
                    // One turn at a time: the newest thing he said is what she answers next.
                    pending = clean
                    return
                }
                State.LISTENING -> Unit
            }
            state = State.THINKING
        }
        runTurn(clean)
    }

    private suspend fun runTurn(text: String) {
        val reply = runCatching { answer(text) }.getOrElse { "" }
        if (reply.isNotBlank()) {
            lastSaid = reply
            gate.withLock { state = State.SPEAKING }
            runCatching { speak(reply) }
        }
        val next = gate.withLock {
            state = if (running) State.LISTENING else State.IDLE
            pending.also { pending = null }
        }
        turns++
        // A phrase that arrived while she was answering becomes the next turn on its own.
        if (next != null && next.isNotBlank() && running) {
            gate.withLock { state = State.THINKING }
            runTurn(next)
        }
    }
}
