package com.manzouma.app.data

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pictures of another project's screens, made where that project can actually be compiled.
 *
 * The app cannot run another project's Kotlin, so it does the two things it honestly can:
 * it puts the shot test and the render-only workflow into the project itself (no hand work,
 * no APK build), then it asks GitHub to run them and brings the PNGs back into the chat.
 *
 * The pictures are the project's own composables, drawn by Robolectric in native graphics
 * mode. Nothing here builds an APK, signs anything, or publishes a release.
 */
object ProjectShots {

    /** What one call ended with: the line he reads, and the pictures to show with it. */
    class Outcome(val said: BiText, val pictures: List<File>)

    private const val WORKFLOW_PATH = ".github/workflows/nora-shots.yml"
    private const val CHECKS_PATH = ".github/workflows/nora-checks.yml"

    /** The render-only workflow the app writes into the project when it has none. */
    private fun workflowYaml(): String = """
name: nora-shots

# Pictures only. This workflow never assembles, signs or publishes an APK: it draws the
# project's own composables with Robolectric and keeps the PNGs.

on:
  workflow_dispatch:
  push:
    paths: ['app/**', '.github/workflows/nora-shots.yml']

jobs:
  shots:
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: .
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"
      - uses: gradle/actions/setup-gradle@v4
      - name: Draw the screens
        run: sh ./gradlew :app:testDebugUnitTest --no-daemon --console=plain --tests '*ShotsTest'
      - name: Keep the pictures
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: shots
          path: app/build/shots/*.png
          if-no-files-found: warn
""".trimIndent()

    /** The checks workflow: compile, lint, tests, pictures. Written into any project. */
    private fun checksYaml(): String = """
name: nora-checks

# The same checks Nora's own app runs, written into this project: it compiles, lints, runs the
# tests and keeps the pictures. It never assembles, signs or publishes an APK.

on:
  workflow_dispatch:
  push:
    paths: ['app/**', '.github/workflows/nora-checks.yml']

jobs:
  checks:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"
      - uses: gradle/actions/setup-gradle@v4
      - name: Compile
        run: sh ./gradlew :app:compileDebugKotlin --no-daemon --console=plain
      - name: Lint
        run: sh ./gradlew :app:lintDebug --no-daemon --console=plain
      - name: Tests and pictures
        run: sh ./gradlew :app:testDebugUnitTest --no-daemon --console=plain
      - name: Keep the pictures
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: shots
          path: app/build/shots/*.png
          if-no-files-found: warn
""".trimIndent()

    /** The shot test the app writes into the project when it has none. */
    private fun testSource(pkg: String, composable: String): Pair<String, String> {
        val directory = "app/src/test/java/" + pkg.replace('.', '/') + "/ShotsTest.kt"
        return directory to """
package $pkg

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The project's screens, drawn on a machine: no emulator, no device, no APK.
 * Written by Nora so a render needs nothing done by hand.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShotsTest {

    @get:Rule
    val rule = createComposeRule()

    private fun shoot(name: String, screen: @Composable () -> Unit) {
        rule.setContent { screen() }
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val out = File("build/shots").apply { mkdirs() }
        File(out, "${'$'}name.png").outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }

    @Test
    fun theScreen() {
        shoot("01_screen") { $composable() }
    }
}
""".trimIndent()
    }

    /**
     * The whole loop in one call: make sure the project can draw, ask GitHub to draw, bring
     * the pictures back.
     */
    suspend fun shoot(
        repo: String,
        branch: String,
        pkg: String,
        composable: String,
        tokenLabel: String,
        vault: VaultStore,
        mediaFolder: File
    ): Outcome = withContext(Dispatchers.IO) {
        val clean = repo.trim().removePrefix("https://github.com/").trimEnd('/')
        if (clean.count { it == '/' } != 1) {
            return@withContext Outcome(
                BiText(
                    "لازم اسم المستودع بالشكل owner/name.",
                    "I need the repository as owner/name."
                ),
                emptyList()
            )
        }
        val token = vault.get(tokenLabel)
        if (token.isNullOrBlank()) {
            return@withContext Outcome(
                BiText(
                    "بدي توكن جيت هاب عشان أضيف اختبار اللقطات وأشغّله. خزّنه بالخزنة باسم «" +
                        tokenLabel + "» وقول لي تاني، وأنا بكمّل لحالي.",
                    "I need a GitHub token to add the shot test and run it. Store it in the vault as \"" +
                        tokenLabel + "\" and tell me again, and I will do the rest myself."
                ),
                emptyList()
            )
        }

        // 1. The project can draw: the test and the render-only workflow go in if missing.
        val test = testSource(pkg, composable)
        val wroteTest = ensureFile(clean, branch, test.first, test.second, token)
        val wroteWorkflow = ensureFile(clean, branch, WORKFLOW_PATH, workflowYaml(), token)
        if (wroteTest == null || wroteWorkflow == null) {
            return@withContext Outcome(
                BiText(
                    "ما قدرت أكتب ملفات اللقطات بالمستودع " + clean + ". يمكن التوكن ما عنده صلاحية كتابة.",
                    "I could not write the shot files into " + clean + ". The token may have no write access."
                ),
                emptyList()
            )
        }

        // 2. Ask GitHub to draw them.
        val dispatched = dispatch(clean, branch, token)
        if (!dispatched) {
            return@withContext Outcome(
                BiText(
                    "حطيت اختبار اللقطات بالمشروع، بس ما قدرت أشغّله على جيت هاب.",
                    "The shot test is in the project, but I could not start it on GitHub."
                ),
                emptyList()
            )
        }

        // 3. Wait for the run, then take the pictures.
        val run = awaitRun(clean, token)
            ?: return@withContext Outcome(
                BiText(
                    "المشروع صار فيه اختبار اللقطات، والتشغيل ما خلص بوقت معقول. جرّب بعد شوي.",
                    "The project now carries the shot test, but the run did not finish in time. Try again in a while."
                ),
                emptyList()
            )
        if (run.second != "success") {
            Pipeline.tested(clean, false, run.second)
            return@withContext Outcome(
                BiText(
                    "اختبار اللقطات اشتغل وطلع بفشل (" + run.second + "). المشروع صار فيه الملفات، " +
                        "وبدي أصلّح الغلط قبل ما أعطيك صورة.",
                    "The shot run finished as " + run.second + ". The files are in the project, and I need to " +
                        "fix the failure before I hand you a picture."
                ),
                emptyList()
            )
        }
        val pictures = download(clean, run.first, token, mediaFolder)
        if (pictures.isEmpty()) {
            return@withContext Outcome(
                BiText(
                    "التشغيل نجح بس ما نزلت صور. جرّب تاني.",
                    "The run succeeded but no pictures came down. Try again."
                ),
                emptyList()
            )
        }
        Pipeline.rendered(clean)
        Pipeline.tested(clean, true, "")
        Outcome(
            BiText(
                "هاي صور حقيقية من كود المشروع نفسه: التطبيق حط اختبار اللقطات وملف التشغيل بالمستودع " +
                    clean + "، وشغّلهم على جيت هاب، ونزّل الصور. ولا بناء APK ولا توقيع بهالطريق.",
                "These are real pictures of the project's own code: the app put the shot test and the " +
                    "render-only workflow into " + clean + ", ran them on GitHub, and brought the pictures " +
                    "back. No APK build and no signing on this route."
            ),
            pictures
        )
    }

    // --- GitHub, the four calls this needs ------------------------------------------------

    private fun api(path: String): URL = URL("https://api.github.com" + path)

    private fun open(url: URL, token: String, method: String): HttpURLConnection =
        (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("Authorization", "Bearer " + token)
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "nora-app")
            connectTimeout = 20_000
            readTimeout = 40_000
            if (method != "GET") doOutput = true
        }

    /** Writes a file into the repo: created when it is absent, updated when it is there. */
    private fun ensureFile(
        repo: String,
        branch: String,
        path: String,
        content: String,
        token: String
    ): String? = runCatching {
        val encoded = android.util.Base64.encodeToString(
            content.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP
        )
        var sha: String? = null
        val head = open(api("/repos/" + repo + "/contents/" + path + "?ref=" + branch), token, "GET")
        if (head.responseCode == 200) {
            val body = head.inputStream.bufferedReader().readText()
            sha = JSONObject(body).optString("sha").ifBlank { null }
        }
        head.disconnect()
        val payload = JSONObject().apply {
            put("message", "nora: the shot test and the render-only workflow")
            put("content", encoded)
            put("branch", branch)
            if (sha != null) put("sha", sha)
        }
        val put = open(api("/repos/" + repo + "/contents/" + path), token, "PUT")
        put.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = put.responseCode
        put.disconnect()
        if (code == 200 || code == 201) path else null
    }.getOrNull()

    private fun dispatch(
        repo: String,
        branch: String,
        token: String,
        workflow: String = "nora-shots.yml"
    ): Boolean = runCatching {
        val call = open(api("/repos/" + repo + "/actions/workflows/nora-shots.yml/dispatches"), token, "POST")
        val body = JSONObject().put("ref", branch).toString()
        call.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = call.responseCode
        call.disconnect()
        code == 204
    }.getOrDefault(false)

    /** The newest run of the shot workflow, once it is over: its id and how it ended. */
    private suspend fun awaitRun(
        repo: String,
        token: String,
        workflow: String = "nora-shots.yml"
    ): Pair<Long, String>? {
        var waited = 0
        while (waited < 420_000) {
            delay(10_000)
            waited += 10_000
            val found = runCatching {
                val call = open(api("/repos/" + repo + "/actions/workflows/nora-shots.yml/runs?per_page=1"), token, "GET")
                val body = call.inputStream.bufferedReader().readText()
                call.disconnect()
                val runs = JSONObject(body).optJSONArray("workflow_runs") ?: JSONArray()
                if (runs.length() == 0) null else runs.getJSONObject(0)
            }.getOrNull() ?: continue
            val id = found.optLong("id")
            val status = found.optString("status")
            val conclusion = found.optString("conclusion")
            if (status == "completed") return id to conclusion
        }
        return null
    }

    /** The PNGs of a finished run, unzipped into the chat's own folder. */
    private fun download(repo: String, runId: Long, token: String, mediaFolder: File): List<File> =
        runCatching {
            val list = open(api("/repos/" + repo + "/actions/runs/" + runId + "/artifacts"), token, "GET")
            val body = list.inputStream.bufferedReader().readText()
            list.disconnect()
            val artifacts = JSONObject(body).optJSONArray("artifacts") ?: JSONArray()
            if (artifacts.length() == 0) return@runCatching emptyList()
            val id = artifacts.getJSONObject(0).optLong("id")
            val zip = open(api("/repos/" + repo + "/actions/artifacts/" + id + "/zip"), token, "GET")
            val out = mutableListOf<File>()
            mediaFolder.mkdirs()
            ZipInputStream(zip.inputStream).use { stream ->
                var entry = stream.nextEntry
                var index = 0
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".png", ignoreCase = true)) {
                        index += 1
                        val name = entry.name.substringAfterLast('/')
                        val file = File(mediaFolder, "project-" + System.currentTimeMillis() + "-" + index + "-" + name)
                        val part = File(file.parentFile, file.name + ".part")
                        FileOutputStream(part).use { target -> stream.copyTo(target) }
                        if (part.length() > 0L && part.renameTo(file)) out.add(file) else part.delete()
                    }
                    entry = stream.nextEntry
                }
            }
            zip.disconnect()
            out.take(5)
        }.getOrDefault(emptyList())

    /**
     * The checks for any project: the workflow goes in, it runs, and each step comes back
     * passed or failed in words. No APK is built on this path either.
     */
    suspend fun checks(
        repo: String,
        branch: String,
        tokenLabel: String,
        vault: VaultStore
    ): BiText = withContext(Dispatchers.IO) {
        val clean = repo.trim().removePrefix("https://github.com/").trimEnd('/')
        if (clean.count { it == '/' } != 1) {
            return@withContext BiText(
                "لازم اسم المستودع بالشكل owner/name.",
                "I need the repository as owner/name."
            )
        }
        val token = vault.get(tokenLabel)
        if (token.isNullOrBlank()) {
            return@withContext BiText(
                "بدي توكن جيت هاب عشان أحط الفحوصات وأشغّلها. خزّنه بالخزنة باسم «" + tokenLabel +
                    "» وقول لي تاني.",
                "I need a GitHub token to write the checks and run them. Store it in the vault as \"" +
                    tokenLabel + "\" and tell me again."
            )
        }
        val wrote = ensureFile(clean, branch, CHECKS_PATH, checksYaml(), token)
        if (wrote == null) {
            return@withContext BiText(
                "ما قدرت أكتب ملف الفحوصات بالمستودع " + clean + ". يمكن التوكن ما عنده صلاحية كتابة.",
                "I could not write the checks file into " + clean + ". The token may have no write access."
            )
        }
        if (!dispatch(clean, branch, token, "nora-checks.yml")) {
            return@withContext BiText(
                "كتبت الفحوصات بالمشروع، بس ما قدرت أشغّلها على جيت هاب.",
                "The checks are in the project, but I could not start them on GitHub."
            )
        }
        val run = awaitRun(clean, token, "nora-checks.yml")
            ?: return@withContext BiText(
                "الفحوصات اتكتبت واتطلبت، والنتيجة ما رجعتش بوقت معقول.",
                "The checks were written and asked for, and no result came back in time."
            )
        val passed = run.second == "success"
        Pipeline.tested(clean, passed, if (passed) "" else run.second)
        val steps = stepsOf(clean, run.first, token)
        val lines = ArrayList<String>()
        lines.add(
            if (passed) "الفحوصات نجحت كلها على " + clean + "."
            else "الفحوصات وقفت على " + clean + " (" + run.second + ")."
        )
        if (steps.isNotEmpty()) lines.add(steps)
        lines.add(
            "الملف اللي كتبته: " + CHECKS_PATH + " — كومبايل، لينت، اختبارات، وصور. مفيش بناء APK ولا توقيع."
        )
        val text = lines.joinToString("\n")
        BiText(text, text)
    }

    /** Each step's own verdict, so a failure names the step that failed. */
    private fun stepsOf(repo: String, runId: Long, token: String): String = runCatching {
        val call = open(api("/repos/" + repo + "/actions/runs/" + runId + "/jobs"), token, "GET")
        val body = call.inputStream.bufferedReader().readText()
        call.disconnect()
        val jobs = JSONObject(body).optJSONArray("jobs") ?: JSONArray()
        val parts = ArrayList<String>()
        for (i in 0 until jobs.length()) {
            val steps = jobs.getJSONObject(i).optJSONArray("steps") ?: continue
            for (j in 0 until steps.length()) {
                val step = steps.getJSONObject(j)
                val name = step.optString("name")
                val verdict = step.optString("conclusion")
                if (name.isBlank() || verdict.isBlank()) continue
                parts.add(name + ": " + (if (verdict == "success") "نجح" else verdict))
            }
        }
        parts.joinToString(" · ")
    }.getOrDefault("")
}
