package com.manzouma.app.chat

import com.manzouma.app.net.NoraApi
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The worker answers 409 when the same request is still being answered. That is a wait, not a
 * failure: the request is tried again once instead of putting a failure line under his message.
 */
// The request body is built with org.json, which is a stub on a plain JVM test: it answers
// "not mocked" and the poster is never reached. Robolectric brings the real thing.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoraBrainBusyTest {

    private val realPoster = NoraBrain.poster
    private val realWaits = NoraBrain.retryWaitsMs

    // Three tries in all, with no real waiting: the rule is what is tested, not the clock.
    @Before
    fun setUp() {
        NoraBrain.retryWaitsMs = listOf(0L, 0L)
    }

    @After
    fun restore() {
        NoraBrain.poster = realPoster
        NoraBrain.retryWaitsMs = realWaits
    }

    private fun request() = NoraBrain.Request(
        text = "قول تمام",
        topicId = null,
        history = emptyList(),
        persona = com.manzouma.app.data.Persona(),
        memory = emptyList(),
        deep = false
    )

    @Test
    fun aBusyAnswerIsWaitedOnRatherThanFailed() = runBlocking {
        var calls = 0
        NoraBrain.poster = { _, _ ->
            calls += 1
            if (calls == 1) throw NoraApi.HttpException(409, "{\"error\":\"still_working\"}")
            JSONObject().put("reply", "تمام").put("turns", 1)
        }
        val answer = NoraBrain.reply(request())
        assertEquals("تمام", answer.text)
        assertEquals("the request was tried again", 2, calls)
    }

    /** A dropped connection is the same "not now" as a busy worker: tried again, not reported. */
    @Test
    fun aTimeoutIsTriedAgain() = runBlocking {
        var calls = 0
        NoraBrain.poster = { _, _ ->
            calls += 1
            if (calls == 1) throw java.net.SocketTimeoutException("timeout")
            JSONObject().put("reply", "تمام").put("turns", 1)
        }
        val answer = NoraBrain.reply(request())
        assertEquals("تمام", answer.text)
        assertEquals("a dropped connection is tried again", 2, calls)
    }

    /** A refusal the server meant is the server's answer: it is not tried again. */
    @Test
    fun aRefusalIsNotRetried() = runBlocking {
        var calls = 0
        NoraBrain.poster = { _, _ ->
            calls += 1
            throw NoraApi.HttpException(413, "{\"error\":\"media too large\"}")
        }
        val failed = runCatching { NoraBrain.reply(request()) }.isFailure
        assertTrue("a refusal is a failure", failed)
        assertEquals("and it is not tried again", 1, calls)
    }

    /** The bubble is told it is still being worked on, on every wait. */
    @Test
    fun theChatIsToldItIsStillBeingWorkedOn() = runBlocking {
        var calls = 0
        var told = 0
        NoraBrain.poster = { _, _ ->
            calls += 1
            if (calls <= 2) throw NoraApi.HttpException(409, "{\"error\":\"still_working\"}")
            JSONObject().put("reply", "تمام").put("turns", 1)
        }
        val answer = NoraBrain.reply(request().copy(onWaiting = { told += 1 }))
        assertEquals("تمام", answer.text)
        assertEquals("two waits were announced", 2, told)
    }

    @Test
    fun aRealErrorIsNotRetried() = runBlocking {
        var calls = 0
        NoraBrain.poster = { _, _ ->
            calls += 1
            throw NoraApi.HttpException(500, "boom")
        }
        val failed = runCatching { NoraBrain.reply(request()) }.isFailure
        assertTrue("a server error is still a failure", failed)
        assertEquals("and it is not retried", 1, calls)
    }
}
