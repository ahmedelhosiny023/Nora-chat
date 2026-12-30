package com.manzouma.app.data

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

/** A tool he added, called by name: what runs, what is refused, and what he reads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ToolCallsTest {

    private lateinit var server: HttpServer
    private var replyBody = """{"rate":"50.1","base":"USD"}"""
    private var hits = 0
    private val queries = mutableListOf<String>()

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/latest") { exchange ->
            hits++
            queries.add(exchange.requestURI.query ?: "")
            val bytes = replyBody.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun registry(): ToolRegistry {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        registry.all().forEach { registry.remove(it.id) }
        return registry
    }

    private fun ratesSpec() = ToolSpec(
        id = "rates",
        title = "أسعار الصرف",
        about = "بيرجع سعر الصرف",
        kind = ToolKind.API,
        target = "GET http://127.0.0.1:" + server.address.port + "/latest?base={base}",
        inputs = listOf(ToolInput("base", "text"))
    )

    /**
     * The tool as it stands after being added: in the registry, marked as proven.
     *
     * It is put in directly rather than through the adder, because the adder refuses a tool
     * that needs his word — which is the one thing a refusal test has to hold.
     */
    private fun registered(spec: ToolSpec): ToolRegistry {
        val registry = registry()
        registry.put(spec.copy(tested = true))
        hits = 0
        queries.clear()
        return registry
    }

    @Test
    fun anAddedToolRunsWhenSheNamesIt() = runBlocking {
        val registry = registered(ratesSpec())

        val line = ToolCalls.run(registry, "rates", JSONObject().put("base", "usd"))

        assertEquals(1, hits)
        assertEquals("base=usd", queries.single())
        assertTrue("his value reached the tool", line.ar.contains("50.1"))
        assertTrue("and the answer is readable", line.ar.contains("rate: 50.1"))
    }

    @Test
    fun aToolThatNeedsHisWordIsNeverRunByItself() = runBlocking {
        val registry = registered(ratesSpec().copy(needs = ToolNeeds.HIS_WORD))

        val line = ToolCalls.run(registry, "rates", JSONObject().put("base", "usd"))

        assertEquals("nothing was called", 0, hits)
        assertTrue(line.ar.contains("موافقتك"))
    }

    @Test
    fun aMissingInputIsAskedForInsteadOfGuessed() = runBlocking {
        val registry = registered(ratesSpec())

        val line = ToolCalls.run(registry, "rates", JSONObject())

        assertEquals(0, hits)
        assertTrue(line.ar.contains("base"))
    }

    @Test
    fun aNameTheRegistryDoesNotKnowSaysSo() = runBlocking {
        val registry = registered(ratesSpec())

        val line = ToolCalls.run(registry, "weather", JSONObject())

        assertEquals(0, hits)
        assertTrue(line.ar.contains("weather"))
    }
}
