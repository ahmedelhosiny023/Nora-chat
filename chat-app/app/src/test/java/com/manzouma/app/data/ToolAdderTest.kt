package com.manzouma.app.data

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/** Adding a tool: the manifest, the one test call, and the rules that stop it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ToolAdderTest {

    /** A registry with nothing in it: the test starts from zero, not from the built-ins. */
    private fun registry(): ToolRegistry {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        registry.all().forEach { registry.remove(it.id) }
        return registry
    }

    @Test
    fun theManifestComesOutOfWhatTheModelWrote() {
        val reply = """
            تمام، هيدا الوصف:
            {"id":"rates","title":"أسعار الصرف","about":"بيرجع سعر الصرف","kind":"api",
             "target":"GET https://api.example.test/latest?base={base}",
             "inputs":[{"name":"base","type":"text"}],"returns":"text"}
            وجاهزة.
        """.trimIndent()
        val spec = ToolAdder.manifestFrom(reply)
        assertNotNull(spec)
        assertEquals("rates", spec!!.id)
        assertEquals(ToolKind.API, spec.kind)
        assertEquals(1, spec.inputs.size)
        assertNull(ToolAdder.manifestFrom("ما فهمت شي"))
    }

    @Test
    fun aToolThatSpendsOrSignsInIsRefusedBeforeItIsCalled() = runBlocking {
        var called = false
        val spec = ToolSpec(
            id = "buy",
            title = "شراء",
            about = "بيشتري منتج ويدفع",
            kind = ToolKind.API,
            target = "POST https://shop.example.test/checkout"
        )
        val outcome = ToolAdder.install(registry(), spec) { called = true; "ok" }
        assertFalse(outcome.installed)
        assertFalse("nothing was called", called)
    }

    @Test
    fun aRealAnswerRegistersTheTool() = runBlocking {
        val registry = registry()
        val spec = ToolSpec(
            id = "rates",
            title = "أسعار الصرف",
            about = "بيرجع سعر الصرف",
            kind = ToolKind.API,
            target = "GET https://api.example.test/latest"
        )
        val outcome = ToolAdder.install(registry, spec) { "{\"base\":\"USD\",\"rate\":50.1}" }
        assertTrue(outcome.installed)
        assertNotNull(registry.get("rates"))
        assertTrue(registry.get("rates")!!.tested)
    }

    @Test
    fun anEmptyOrFailedAnswerRegistersNothing() = runBlocking {
        val registry = registry()
        val spec = ToolSpec(
            id = "broken",
            title = "أداة مكسورة",
            about = "بترجع خطأ",
            kind = ToolKind.API,
            target = "GET https://api.example.test/broken"
        )
        assertFalse(ToolAdder.install(registry, spec) { "error: 500" }.installed)
        assertFalse(ToolAdder.install(registry, spec) { throw java.io.IOException("no answer") }.installed)
        assertNull(registry.get("broken"))
    }

    @Test
    fun aToolIsCalledWithItsOwnInputs() = runBlocking {
        var seen = ""
        val http = HttpServer.create(InetSocketAddress("127.0.0.1", 8799), 0)
        http.executor = Executors.newSingleThreadExecutor()
        http.createContext("/latest") { exchange ->
            seen = exchange.requestURI.query ?: ""
            val body = "{\"ok\":true}".toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        http.start()
        try {
            val spec = ToolSpec(
                id = "rates",
                title = "أسعار الصرف",
                about = "بيرجع سعر الصرف",
                kind = ToolKind.API,
                target = "GET http://127.0.0.1:8799/latest?base={base}",
                inputs = listOf(ToolInput("base", "text"))
            )
            val answer = ToolRunner.call(spec, mapOf("base" to "usd"))
            assertTrue(ToolRunner.looksReal(answer))
            assertEquals("base=usd", seen)
        } finally {
            http.stop(0)
        }
    }
}
