package com.manzouma.app

import com.manzouma.app.data.AppConfig
import com.manzouma.app.data.Chain
import com.manzouma.app.data.Council
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * One real call through the live council route, with the token handed in.
 *
 * It runs only when a token is present, so a build without the secret still runs every other
 * test; with the token it is the install-time proof that the seats answer and the sentences
 * are the ones he will read.
 *
 *     NORA_LIVE_TOKEN=... ./gradlew :app:testDebugUnitTest --tests "*CouncilLiveTest"
 */
class CouncilLiveTest {

    private fun token(): String = System.getenv("NORA_LIVE_TOKEN").orEmpty().trim()

    @Test
    fun theMainSeatAnswersThroughTheRealRoute() = runBlocking {
        val token = token()
        assumeTrue("no NORA_LIVE_TOKEN: skipping the live council call", token.isNotBlank())
        AppConfig.forTest(AppConfig.BASE_URL, token)

        val answer = Council.ask(Council.MAIN, "قول تمام بالعربي بس.")
        assertTrue("the seat answered: $answer", answer is Council.Answer.Said)
        val reply = (answer as Council.Answer.Said).reply
        assertTrue("and it said something", reply.isNotBlank())
        assertTrue("and the chain does not stop on a real answer", Chain.stoppedFor(Chain.Model.MAIN, answer) == null)
    }

    @Test
    fun aPaidSeatNeverReachesTheNetwork() = runBlocking {
        AppConfig.forTest(AppConfig.BASE_URL, token().ifBlank { "unused" })
        val answer = Council.ask("anthropic/claude-sonnet-4.5", "x")
        assertTrue(answer is Council.Answer.NotFree)
    }
}
