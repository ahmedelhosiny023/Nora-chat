package com.manzouma.app

import com.manzouma.app.data.AppConfig
import com.manzouma.app.data.ChatAttachment
import com.manzouma.app.data.ChatAttachmentKind
import com.manzouma.app.data.ProjectStore
import com.manzouma.app.ui.ChatHost
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest

/**
 * The whole loop, app side: words in, an APK out, and the compiler's own words when it breaks.
 *
 * The worker is a stub here on purpose — it answers with the bytes of an APK that was really
 * built by gradle on this machine, and with a compiler error that gradle really printed. What
 * this proves is the app's half: the project is written as files, zipped, sent, the job is
 * watched, and the result lands in the thread as a file. The runner's half is not proved here.
 *
 * It needs the two artefacts handed in, so it skips when they are not:
 *
 *     NORA_PROOF_APK=.../app-debug.apk NORA_PROOF_ERROR="e: ... Unresolved reference" \
 *       ./gradlew :app:testDebugUnitTest --tests "*BuildLoopTest"
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuildLoopTest {

    private lateinit var server: HttpServer
    private var jobStatus = "done"
    private var jobError = ""
    private lateinit var apk: File
    private val uploaded = mutableListOf<Int>()

    private fun apkPath(): String = System.getenv("NORA_PROOF_APK").orEmpty()
    private fun compilerError(): String = System.getenv("NORA_PROOF_ERROR").orEmpty()

    @Before
    fun setUp() {
        val path = apkPath()
        assumeTrue("no NORA_PROOF_APK: skipping the loop", path.isNotBlank())
        apk = File(path)
        assumeTrue("the APK is not there", apk.isFile)

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/chat") { exchange ->
            // Her answer, as the worker would send it: the call, and no words.
            answer(
                exchange, 200,
                """{"reply":"","app_tool_call":{"name":"android_build","args":{}}}"""
            )
        }
        server.createContext("/media/tools") { exchange ->
            answer(exchange, 200, """{"tools":["android_build"]}""")
        }
        server.createContext("/media/blob/out-1") { exchange ->
            val bytes = apk.readBytes()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/media/blob") { exchange ->
            uploaded.add(exchange.requestBody.readBytes().size)
            answer(exchange, 200, """{"blob_id":"up-1"}""")
        }
        server.createContext("/media/job") { exchange ->
            val path = exchange.requestURI.path
            when {
                path.endsWith("/ack") -> answer(exchange, 200, "{}")
                path.contains("/job/") -> answer(
                    exchange, 200,
                    if (jobStatus == "done") {
                        """{"job_id":"job-1","tool":"android_build","status":"done",
                           "outputs":[{"blob_id":"out-1","name":"app-debug.apk",
                           "mime":"application/vnd.android.package-archive","size":${apk.length()}}]}"""
                    } else {
                        """{"job_id":"job-1","tool":"android_build","status":"failed",
                           "error":${JSONObject.quote(jobError)}}"""
                    }
                )
                else -> answer(
                    exchange, 200,
                    """{"job_id":"job-1","tool":"android_build","status":"queued"}"""
                )
            }
        }
        server.createContext("/memory") { exchange -> answer(exchange, 200, """{"memory":null}""") }
        server.start()
        AppConfig.forTest("http://127.0.0.1:" + server.address.port, "test-token")
    }

    @After
    fun tearDown() {
        if (this::server.isInitialized) server.stop(0)
    }

    private fun answer(exchange: HttpExchange, code: Int, body: String) {
        val bytes = body.toByteArray()
        exchange.sendResponseHeaders(code, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    /** The project as she writes it: the app's own source, and nothing the runner scaffolds. */
    private fun writeProject(): File {
        val app = RuntimeEnvironment.getApplication()
        val project = ProjectStore(app, "proof")
        project.write(
            "app/src/main/java/com/example/shop/MainActivity.kt",
            """
            package com.example.shop

            import android.app.Activity
            import android.os.Bundle
            import android.widget.TextView

            class MainActivity : Activity() {
                override fun onCreate(saved: Bundle?) {
                    super.onCreate(saved)
                    setContentView(TextView(this).apply { text = "المخزون والكاشير" })
                }
            }
            """.trimIndent()
        )
        project.write(
            "app/src/main/AndroidManifest.xml",
            """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application android:label="Shop" />
            </manifest>"""
        )
        val zip = File(app.cacheDir, "proof-project.zip")
        return project.zip(zip) ?: error("nothing to zip")
    }

    /** Sends the project as a message and waits for the file to come back in the thread. */
    private fun runLoop(): ChatHost {
        val app = RuntimeEnvironment.getApplication()
        val zip = writeProject()
        val host = ChatHost(CoroutineScope(Dispatchers.Unconfined), app)
        host.actions(onClose = {}).onSendAttachment(
            "ابنيلي تطبيق المخزون",
            ChatAttachment(ChatAttachmentKind.FILE, zip.absolutePath, zip.name),
            null
        )
        val deadline = System.currentTimeMillis() + 120_000
        while (System.currentTimeMillis() < deadline) {
            val done = host.slice().chatMessages.any { message ->
                message.attachment?.path?.endsWith(".apk") == true ||
                    (message.isFromNora && message.text.ar.contains("التطبيق")) ||
                    (message.isFromNora && message.text.ar.contains("Unresolved"))
            }
            if (done) return host
            Thread.sleep(500)
        }
        return host
    }

    @Test
    fun theProjectGoesUpAndTheApkComesBackAsAFile() {
        val host = runLoop()
        val message = host.slice().chatMessages.lastOrNull { it.isFromNora }
        assertNotNull("she answered", message)

        val file = host.slice().chatMessages
            .mapNotNull { it.attachment }
            .map { File(it.path) }
            .firstOrNull { it.name.endsWith(".apk") }
        assertNotNull("the APK came back as a file on a message", file)
        assertEquals("the file is the build's own bytes", md5(apk), md5(file!!))
        assertTrue("something was uploaded", uploaded.isNotEmpty())
    }

    @Test
    fun aBrokenFileComesBackAsTheCompilersOwnWords() {
        jobStatus = "failed"
        jobError = compilerError()
        assumeTrue("no NORA_PROOF_ERROR: skipping the failing build", jobError.isNotBlank())

        val host = runLoop()
        val said = host.slice().chatMessages.filter { it.isFromNora }.joinToString("\n") { it.text.ar }
        assertTrue("the compiler's own line is what he reads: $said", said.contains("Unresolved reference"))
        assertTrue("and it names the file", said.contains("MainActivity.kt"))
    }

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5").digest(file.readBytes())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
