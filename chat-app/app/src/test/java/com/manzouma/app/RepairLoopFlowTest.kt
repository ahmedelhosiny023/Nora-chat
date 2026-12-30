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
 * The repair loop, driven end to end through the app: build fails, she reads the compiler's
 * own words, writes the fix, and the build that follows returns the APK.
 *
 * The worker is a stub; the compiler error and the APK are real artefacts handed in through
 * the environment, so what she reads is a real compiler line and what lands in the thread is
 * a real APK's bytes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepairLoopFlowTest {

    private lateinit var server: HttpServer
    private lateinit var apk: File
    private var compilerError = ""
    private var builds = 0
    private var renders = 0
    private val jobTools = mutableListOf<String>()
    private var renderFails = false
    private var failAlways = false
    private var replyWithWords = false
    private var writeSameBytes = false
    private var writeExtraFile = false
    private val chatBodies = mutableListOf<String>()
    private val chatTexts = mutableListOf<String>()
    private var fixRound = 0
    // The same project the app itself writes into: id "app", not a test-only one.
    private val project = ProjectStore(RuntimeEnvironment.getApplication())

    private val mainPath = "app/src/main/java/com/example/shop/MainActivity.kt"
    private val broken = """
        class MainActivity {
            fun total() = items.size + stockCount
        }
    """.trimIndent()
    private val fixed = """
        class MainActivity {
            val stockCount = 2
            fun total() = items.size + stockCount
        }
    """.trimIndent()

    @Before
    fun setUp() {
        val path = System.getenv("NORA_PROOF_APK").orEmpty()
        compilerError = System.getenv("NORA_PROOF_ERROR").orEmpty()
        assumeTrue("no NORA_PROOF_APK", path.isNotBlank())
        assumeTrue("no NORA_PROOF_ERROR", compilerError.isNotBlank())
        apk = File(path)
        assumeTrue("the APK is not there", apk.isFile)
        // A test should not wait fifteen seconds a look.
        assumeTrue("poll set by the runner of this test", System.getenv("NORA_BUILD_POLL_MS") != null)

        project.list().forEach { project.remove(it) }
        project.write(mainPath, broken)
        project.write("app/src/main/AndroidManifest.xml", "<manifest/>")

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/chat") { exchange ->
            val body = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            chatBodies.add(body)
            chatTexts.add(runCatching { JSONObject(body).optString("text") }.getOrDefault(""))
            when {
                body.contains("البناء فشل") -> {
                    val reply = when {
                        replyWithWords ->
                            """{"reply":"لازم نغيّر تصميم الشاشة قبل ما ينبني."}"""
                        writeSameBytes ->
                            """{"reply":"","app_tool_call":{"name":"project_write","args":{
                               "path":${JSONObject.quote(mainPath)},"text":${JSONObject.quote(broken)}}}}"""
                        writeExtraFile ->
                            """{"reply":"","app_tool_call":{"name":"project_write","args":{
                               "path":"app/src/main/AndroidManifest.xml",
                               "text":"<manifest android:label=\"Shop\"/>"}}}"""
                        failAlways -> {
                            // A different wrong file each round, so every repair really changes
                            // something and the cap is what stops it.
                            fixRound++
                            """{"reply":"","app_tool_call":{"name":"project_write","args":{
                               "path":${JSONObject.quote(mainPath)},
                               "text":${JSONObject.quote(broken + "\n// try " + fixRound)}}}}"""
                        }
                        else ->
                            """{"reply":"","app_tool_call":{"name":"project_write","args":{
                               "path":${JSONObject.quote(mainPath)},"text":${JSONObject.quote(fixed)}}}}"""
                    }
                    answer(exchange, 200, reply)
                }
                else -> answer(
                    exchange, 200,
                    """{"reply":"","app_tool_call":{"name":"android_build","args":{}}}"""
                )
            }
        }
        server.createContext("/media/tools") { e -> answer(e, 200, """{"tools":["android_build"]}""") }
        server.createContext("/media/blob/out-2") { exchange ->
            val bytes = java.util.Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
            )
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/media/blob/out-1") { exchange ->
            val bytes = apk.readBytes()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/media/blob") { e ->
            e.requestBody.readBytes()
            answer(e, 200, """{"blob_id":"up-1"}""")
        }
        server.createContext("/media/job") { exchange ->
            val path = exchange.requestURI.path
            when {
                path.endsWith("/ack") -> answer(exchange, 200, "{}")
                path.contains("/job/") -> {
                    if (jobTools.lastOrNull() == "android_screenshots") {
                        answer(
                            exchange, 200,
                            if (renderFails) {
                                """{"job_id":"j","tool":"android_screenshots","status":"failed",
                                   "error":"this app draws its screen in an activity rather than a composable, and this tool can only draw composables for now"}"""
                            } else {
                                """{"job_id":"j","tool":"android_screenshots","status":"done",
                                   "outputs":[{"blob_id":"out-2","name":"screen-1.png",
                                   "mime":"image/png","size":70}]}"""
                            }
                        )
                        return@createContext
                    }
                    val failing = failAlways || builds == 1
                    answer(
                        exchange, 200,
                        if (failing) {
                            """{"job_id":"j","tool":"android_build","status":"failed",
                               "error":${JSONObject.quote(compilerError)}}"""
                        } else {
                            """{"job_id":"j","tool":"android_build","status":"done",
                               "outputs":[{"blob_id":"out-1","name":"app-debug.apk",
                               "mime":"application/vnd.android.package-archive","size":${apk.length()}}]}"""
                        }
                    )
                }
                else -> {
                    val body = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
                    val tool = runCatching { JSONObject(body).optString("tool") }.getOrDefault("")
                    jobTools.add(tool)
                    if (tool == "android_screenshots") renders++ else builds++
                    answer(exchange, 200, """{"job_id":"j","tool":${
                        JSONObject.quote(tool)
                    },"status":"queued"}""")
                }
            }
        }
        server.createContext("/memory") { e -> answer(e, 200, """{"memory":null}""") }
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

    private fun runLoop(): ChatHost {
        val app = RuntimeEnvironment.getApplication()
        val zip = project.zip(File(app.cacheDir, "repair.zip")) ?: error("nothing to zip")
        val host = ChatHost(CoroutineScope(Dispatchers.Unconfined), app)
        host.actions(onClose = {}).onSendAttachment(
            "ابنيلي التطبيق",
            ChatAttachment(ChatAttachmentKind.FILE, zip.absolutePath, zip.name),
            null
        )
        val deadline = System.currentTimeMillis() + 180_000
        while (System.currentTimeMillis() < deadline) {
            val done = host.slice().chatMessages.any { message ->
                message.attachment?.path?.endsWith(".apk") == true ||
                    (message.isFromNora && message.text.ar.contains("ما قدرت أصلحه")) ||
                    (message.isFromNora && message.text.ar.contains("لازم نغيّر تصميم")) ||
                    (message.isFromNora && message.text.ar.contains("ما تغيّر شي")) ||
                    (message.isFromNora && message.text.ar.contains("ما بقدر أصوّرها"))
            }
            if (done) return host
            Thread.sleep(200)
        }
        return host
    }

    @Test
    fun theErrorReachesHerVerbatimAndHerFixBuilds() {
        val host = runLoop()

        val repairAsk = chatTexts.firstOrNull { it.contains("البناء فشل") }
        assertNotNull("she was asked to fix it", repairAsk)
        // The whole compiler line, exactly, after the JSON is unwrapped: a trimmed newline or
        // a paraphrased sentence fails here.
        assertTrue("the error arrived unchanged", repairAsk!!.contains(compilerError))
        assertTrue("with the file it names", repairAsk.contains("MainActivity.kt"))

        assertEquals("the file she wrote is on disk", fixed, project.read(mainPath))
        val apkMessage = host.slice().chatMessages.firstOrNull {
            it.attachment?.path?.endsWith(".apk") == true
        }
        assertNotNull("the APK landed after the repair", apkMessage)
        assertEquals(md5(apk), md5(File(apkMessage!!.attachment!!.path)))
        assertEquals("two builds: the failing one and the fix", 2, builds)
        assertTrue("the quiet line is gone", host.slice().chatMessages.none { it.id.startsWith("note-") })
    }

    @Test
    fun afterThreeRepairsSheStopsAndSaysWhatIsStillBroken() {
        failAlways = true
        val host = runLoop()
        val said = host.slice().chatMessages.filter { it.isFromNora }.joinToString("\n") { it.text.ar }
        assertTrue("she stopped: $said", said.contains("ما قدرت أصلحه"))
        assertTrue("with the compiler's own line", said.contains("Unresolved reference"))
        assertTrue("and the count", said.contains("٣ محاولات"))
        assertEquals("the first build plus three repairs", 4, builds)
    }

    @Test
    fun wordsInsteadOfAFixStopTheLoopAndReachHim() {
        replyWithWords = true
        val host = runLoop()
        val said = host.slice().chatMessages.filter { it.isFromNora }.joinToString("\n") { it.text.ar }
        assertTrue("her words are the message", said.contains("لازم نغيّر تصميم الشاشة"))
        assertEquals("no second build", 1, builds)
    }

    @Test
    fun aWriteThatChangesNothingDoesNotBurnAnotherBuild() {
        writeSameBytes = true
        val host = runLoop()
        val said = host.slice().chatMessages.filter { it.isFromNora }.joinToString("\n") { it.text.ar }
        assertTrue("said: $said", said.contains("ما تغيّر شي"))
        assertEquals("no rebuild", 1, builds)
    }

    @Test
    fun aFileTheErrorNeverNamedIsSaidOutLoud() {
        writeExtraFile = true
        val host = runLoop()
        val said = host.slice().chatMessages.filter { it.isFromNora }.joinToString("\n") { it.text.ar }
        assertTrue("the extra file is named: $said", said.contains("صلحت كمان"))
        assertTrue(said.contains("AndroidManifest.xml"))
    }

    private fun md5(file: File): String =
        MessageDigest.getInstance("MD5").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    @Test
    fun aScreenFixIsDrawnBeforeTheBuildThatShipsIt() {
        val host = runLoop()
        assertEquals("the render ran once", 1, renders)
        assertEquals("then the build", 2, builds)
        assertEquals(
            "the render came first",
            listOf("android_build", "android_screenshots", "android_build"),
            jobTools
        )
        val png = host.slice().chatMessages.mapNotNull { it.attachment }
            .firstOrNull { it.path.endsWith(".png") }
        assertNotNull("the picture is in the thread", png)
    }

    @Test
    fun aScreenThatCannotBeDrawnStopsBeforeTheBuild() {
        renderFails = true
        val host = runLoop()
        val said = host.slice().chatMessages.filter { it.isFromNora }.joinToString("\n") { it.text.ar }
        assertTrue("his sentence, not the runner's: $said", said.contains("ما بقدر أصوّرها"))
        assertEquals("no build after a refused render", 1, builds)
    }
}
