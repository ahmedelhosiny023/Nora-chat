package com.manzouma.app.data

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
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

/**
 * Making a repository: the request the app sends, and what it says when GitHub says no.
 * A local server stands in for GitHub, so the test needs no network and no real token.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GitHubReposTest {

    private lateinit var server: HttpServer
    private var lastBody = ""
    private var answerCode = 201
    private var deleteCode = 204
    private var pushCode = 201
    private var answerBody = """{"html_url":"https://github.com/ahmed/demo"}"""

    @Before
    fun setUp() {
        val store = VaultStore(RuntimeEnvironment.getApplication())
        store.createWithPattern(listOf(1, 2, 3, 4))
        store.put("github", "test-token")
        GitHubRepos.attachVault(store)

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/repos/ahmed/demo/contents/") { exchange ->
            lastBody = exchange.requestMethod + " " + exchange.requestBody.bufferedReader().readText()
            val bytes = """{"content":{"path":"ok"}}""".toByteArray()
            exchange.sendResponseHeaders(pushCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/repos/ahmed/demo") { exchange ->
            lastBody = exchange.requestMethod
            val bytes = ByteArray(0)
            exchange.sendResponseHeaders(deleteCode, -1)
            exchange.close()
        }
        server.createContext("/user/repos") { exchange ->
            lastBody = exchange.requestBody.bufferedReader().readText()
            val bytes = answerBody.toByteArray()
            exchange.sendResponseHeaders(answerCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        GitHubRepos.useBase("http://127.0.0.1:" + server.address.port)
    }

    @After
    fun tearDown() {
        server.stop(0)
        GitHubRepos.useBase("https://api.github.com")
    }

    @Test
    fun theRepositoryIsAskedForPrivateAsHeSaid() = runBlocking {
        val made = GitHubRepos.create("demo", isPrivate = true, description = "تجربة")
        assertTrue(made.said.ar, made.ok)
        assertEquals("https://github.com/ahmed/demo", made.url)
        val body = JSONObject(lastBody)
        assertEquals("demo", body.getString("name"))
        assertTrue(body.getBoolean("private"))
    }

    @Test
    fun aRefusedTokenIsSaidInWords() = runBlocking {
        answerCode = 403
        answerBody = """{"message":"Resource not accessible by personal access token"}"""
        val made = GitHubRepos.create("demo", isPrivate = true)
        assertTrue(made.said.ar, !made.ok)
        assertTrue(made.said.ar, made.said.ar.contains("403"))
    }

    @Test
    fun anEmptyNameIsAskedBack() = runBlocking {
        val made = GitHubRepos.create("   ", isPrivate = false)
        assertTrue(!made.ok)
        assertTrue(made.said.ar.contains("اسم"))
    }

    @Test
    fun aRepositoryHeNamesIsRemoved() = runBlocking {
        val said = GitHubRepos.remove("ahmed/demo")
        assertTrue(said.ar, said.ar.contains("اتمسح"))
        assertEquals("DELETE", lastBody)
    }

    @Test
    fun aNameThatIsNotThereSaysNothingWasRemoved() = runBlocking {
        deleteCode = 404
        val said = GitHubRepos.remove("ahmed/missing")
        assertTrue(said.ar, said.ar.contains("ما لقيت"))
    }

    @Test
    fun aFileGoesUpWithItsOwnWords() = runBlocking {
        val said = GitHubRepos.pushFile("ahmed/demo", "app/README.md", "# خطة", message = "nora: a file")
        assertTrue(said.ar, said.ar.contains("اترفع"))
        assertTrue(lastBody.startsWith("PUT"))
        assertTrue(lastBody.contains("\"message\":\"nora: a file\""))
        val encoded = lastBody.substringAfter("\"content\":\"").substringBefore("\"")
        val decoded = String(android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP))
        assertEquals("# خطة", decoded)
    }

    @Test
    fun aTokenThatCannotWriteIsSaidInWords() = runBlocking {
        pushCode = 403
        val said = GitHubRepos.pushFile("ahmed/demo", "README.md", "x")
        assertTrue(said.ar, said.ar.contains("403"))
    }
}
