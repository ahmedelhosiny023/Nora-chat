package com.manzouma.app.data

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

/** The copy on the server: what goes up, what comes back, and the failure that must not write. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemoryCloudTest {

    private lateinit var server: HttpServer
    private var replyCode = 200
    private var replyBody = "{}"
    private val seenPaths = mutableListOf<String>()
    private val seenBodies = mutableListOf<String>()

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/memory") { exchange ->
            seenPaths.add(exchange.requestURI.path)
            seenBodies.add(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val bytes = replyBody.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(replyCode, bytes.size.toLong())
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
    fun theWholeMemoryGoesUpAndTheMomentIsKept() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val store = MemoryStore(app)
        store.add("المورّد اسمه مجدي", "من كلامك", at = 1_700_000_000_000)
        store.add("بيفضّل الاجتماعات بعد الظهر", "من كلامك", at = 1_700_000_001_000)
        replyBody = """{"ok":true}"""

        val at = MemoryCloud.save(app, store.toJson())

        assertNotNull("the save is timed", at)
        assertEquals(MemoryCloud.PATH, seenPaths.last())
        val sent = JSONObject(seenBodies.last()).getJSONArray("memory")
        assertEquals(2, sent.length())
        // Newest first, the order the phone keeps them in.
        assertEquals("بيفضّل الاجتماعات بعد الظهر", sent.getJSONObject(0).getString("text"))
        assertEquals(at, MemoryCloud.savedAt(app))
    }

    @Test
    fun theCopyComesBackAsFactsOnAPhoneThatHasNothing() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        replyBody = """
            {"memory":[{"text":"بيشتغل على شورتس حكاية مكان","source":"من المحادثة","at":1700000000000}]}
        """.trimIndent()

        val json = MemoryCloud.load().getOrNull()
        assertNotNull("a copy came back", json)

        val fresh = MemoryStore(app)
        fresh.all().forEach { fresh.remove(it.id) }
        assertTrue(fresh.mergeFrom(json!!) > 0)
        assertEquals("بيشتغل على شورتس حكاية مكان", fresh.all().first().text)
    }

    @Test
    fun aServerThatDidNotAnswerIsNotAnEmptyCopy() = runBlocking {
        // Nothing stored yet: a success with no facts, which a new phone may fill.
        replyBody = """{"memory":[]}"""
        assertNull(MemoryCloud.load().getOrNull())
        assertTrue(MemoryCloud.load().isSuccess)

        // A server that failed: the phone must not read that as "nothing there" and write
        // over a copy it could not see.
        replyCode = 500
        replyBody = """{"error":"boom"}"""
        assertTrue(MemoryCloud.load().isFailure)
    }
}
