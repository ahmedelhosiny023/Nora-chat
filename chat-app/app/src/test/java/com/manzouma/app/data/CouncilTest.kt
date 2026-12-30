package com.manzouma.app.data

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

/** One door to several models, and no invented answers when one is missing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CouncilTest {

    private lateinit var server: HttpServer
    private var reply = """{"reply":"تمام" }"""
    private val seen = mutableListOf<String>()

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/council") { exchange ->
            seen.add(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val bytes = reply.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        AppConfig.forTest("http://127.0.0.1:" + server.address.port, "test-token")
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun aModelThatAnswersComesBackAsItsWords() = runBlocking {
        val answer = Council.ask(Council.MAIN, "اكتب دالة")
        assertTrue(answer is Council.Answer.Said)
        assertEquals("تمام", (answer as Council.Answer.Said).reply)
        val sent = org.json.JSONObject(seen.last())
        assertEquals("the model id travels", Council.MAIN, sent.optString("model"))
        assertEquals("and the prompt", "اكتب دالة", sent.optString("prompt"))
    }

    @Test
    fun aModelThatIsMissingIsNamedAndNotReplaced() = runBlocking {
        reply = """{"error":"model_unavailable","model":"nvidia/nemotron-3.5-lightning:free"}"""
        val answer = Council.ask(Council.MAIN, "اكتب دالة")
        assertTrue(answer is Council.Answer.Missing)
        val text = Chain.stoppedFor(Chain.Model.MAIN, answer)!!.ar
        assertTrue("the model is named", text.contains(Council.MAIN))
        assertTrue("and it says it will not swap", text.contains("موديل تاني"))
    }

    @Test
    fun anAnswerWithNoWordsIsNotTreatedAsAReply() = runBlocking {
        reply = """{"reply":"   "}"""
        assertTrue(Council.ask(Council.MAIN, "x") is Council.Answer.Missing)
    }

    @Test
    fun aGoodAnswerDoesNotStopTheChain() {
        val said = Council.Answer.Said("كود")
        assertEquals(null, Chain.stoppedFor(Chain.Model.MAIN, said))
    }

    @Test
    fun aPaidModelIsNeverAsked() = runBlocking {
        val before = seen.size
        val answer = Council.ask("anthropic/claude-sonnet-4.5", "اكتب")
        assertTrue(answer is Council.Answer.NotFree)
        assertEquals("no call was made", before, seen.size)
        assertTrue(Council.isFree(Council.MAIN))
        assertTrue("the safety seat counts as free", Council.isFree(Council.SAFETY))
    }

    @Test
    fun aBusySeatSaysSoOnceAndIsNotRetried() = runBlocking {
        reply = """{"error":"rate_limited"}"""
        server.removeContext("/council")
        server.createContext("/council") { exchange ->
            seen.add(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val bytes = "{}".toByteArray()
            exchange.sendResponseHeaders(429, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        val before = seen.size
        val answer = Council.ask(Council.MAIN, "اكتب")
        assertTrue("a 429 is capacity, not a fault", answer is Council.Answer.Busy)
        assertEquals("exactly one call, no loop", before + 1, seen.size)
        val text = Chain.stoppedFor(Chain.Model.MAIN, answer)!!.ar
        assertTrue(text.contains("مشغول"))
    }
}
