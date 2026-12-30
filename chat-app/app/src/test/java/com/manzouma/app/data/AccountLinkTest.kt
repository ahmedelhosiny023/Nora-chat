package com.manzouma.app.data

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

/**
 * A link, a sign-in he does himself, a saved session — and no password anywhere in the app.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountLinkTest {

    private lateinit var server: HttpServer
    private var linkBody = """{"url":"https://example.test/signin/abc"}"""
    private var statusBody = """{"connected":false}"""
    private val paths = mutableListOf<String>()

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/accounts/") { exchange ->
            paths.add(exchange.requestURI.path)
            val body = when {
                exchange.requestURI.path.endsWith("/link") -> linkBody
                else -> statusBody
            }
            val bytes = body.toByteArray()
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
    fun theLinkIsTheOnlyThingTheAppNeedsFromHim() = runBlocking {
        val link = AccountLink.link("github")
        assertEquals("https://example.test/signin/abc", link)
        assertTrue(paths.last().endsWith("/accounts/github/link"))
        // A page that is not https is not offered at all.
        linkBody = """{"url":"http://insecure.test/x"}"""
        assertNull(AccountLink.link("github"))
    }

    @Test
    fun theSessionIsRememberedAndThePasswordIsNot() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        assertFalse(AccountLink.connected(app, "openrouter"))

        statusBody = """{"connected":true}"""
        assertTrue(AccountLink.refresh(app, "openrouter"))
        assertTrue("and it stays known", AccountLink.connected(app, "openrouter"))

        statusBody = """{"connected":false}"""
        assertFalse(AccountLink.refresh(app, "openrouter"))
        assertFalse(AccountLink.connected(app, "openrouter"))
    }

    @Test
    fun whatHeReadsSaysWhatToDoAtEachStep() {
        assertTrue(AccountLink.asked("github").ar.contains("بلا ما أحتاج كلمة سرك"))
        assertTrue(AccountLink.landed("github").ar.contains("صار موصول"))
        assertTrue(AccountLink.notYet("github").ar.contains("لسه ما وصلني"))
        assertTrue(AccountLink.noLink("github").ar.contains("ما قدرت"))
    }
}
