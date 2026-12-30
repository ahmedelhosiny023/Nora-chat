package com.manzouma.app.data

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * The command tools: a program run with arguments, and stdout, stderr and the exit code back.
 *
 * The app cannot start a program on the phone's shell without leaving the app's own sandbox,
 * and the worker has no shell at all, so the program runs where it can honestly run: a
 * throwaway Linux container on a CI runner, with a timeout, and nothing of his installed on
 * it. The app dispatches it, waits, and reads the answer back.
 *
 * Only the programs registered here may run. A program that is not installed comes back as a
 * refusal in words, with the reason, and a decision-queue item — never a silent nothing.
 */
object CommandTools {

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var vault: VaultStore? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    fun attachVault(store: VaultStore) {
        vault = store
    }

    /** One registered program: its name, and what it is for, in his words. */
    private class Entry(val id: String, val program: String, val title: String, val about: String)

    private val entries = listOf(
        Entry(
            "cmd_ytdlp", "yt-dlp", "شغّل yt-dlp",
            "بينزّل من لينك فيديو أو صوت. بتحط اللينك وباقي الخيارات زي ما هي"
        ),
        Entry(
            "cmd_ffmpeg", "ffmpeg", "شغّل ffmpeg",
            "بيحوّل أو بيقص ملف صوت أو فيديو. بتحط الخيارات ومسار الملف"
        ),
        Entry(
            "cmd_python", "python3", "شغّل بايثون",
            "بيشغّل سكربت بايثون قصير ويرجّع اللي طبعه"
        ),
        Entry(
            "cmd_git", "git", "شغّل git",
            "أوامر جيت على نسخة مؤقتة، مش على ملفاتك"
        )
    )

    val SPECS: List<ToolSpec> = entries.map { entry ->
        ToolSpec(
            entry.id, entry.title,
            entry.about + " — بيشتغل في حاوية لينكس مؤقتة على سيرفر، مش على تليفونك، وبياخد دقيقة أو دقيقتين",
            ToolKind.COMMAND, entry.program,
            listOf(ToolInput("args", "text"), ToolInput("timeout", "number", required = false)),
            returns = "text"
        )
    }

    suspend fun run(target: String, values: Map<String, String>): BiText = withContext(Dispatchers.IO) {
        val entry = entries.firstOrNull { it.program == target || it.id == target }
            ?: return@withContext BiText(
                "الأمر «" + target + "» مش مسجّل عندي، ومش بشغّل أي أمر مش مسجّل.",
                "\"" + target + "\" is not a registered command, and I do not run unregistered ones."
            )
        val args = values["args"].orEmpty()
        val limit = values["timeout"]?.toIntOrNull()?.coerceIn(10, 600) ?: 180
        val store = vault
        val token = store?.get("github")
        if (token.isNullOrBlank()) {
            return@withContext BiText(
                "بدي توكن جيت هاب عشان أشغّل الأمر على الحاوية. خزّنه بالخزنة باسم «github» وقول لي تاني.",
                "I need a GitHub token to run the command in the container. Store it in the vault as " +
                    "\"github\" and tell me again."
            )
        }
        val repo = "ahmedelhosiny023/nora-render"

        // The router first: a warm sandbox runs it in about a second, and a CI container when
        // the sandbox is cold. Anything unexpected from it — no answer, a refusal, a shape this
        // app does not know — falls through to the direct path below, which never changed.
        val routed = RouterRun.run(
            program = entry.program,
            args = args,
            timeoutSeconds = limit,
            job = "cmd-" + System.currentTimeMillis()
        )
        if (routed != null) {
            val where = if (routed.place == "e2b") "على السحابة" else "على حاوية مؤقتة"
            val head = "شغّلت «" + entry.program + "» " + where + " في " + routed.ms + " مللي ثانية."
            return@withContext if (routed.ok) {
                BiText(
                    head + "\n\n" + routed.text.ifBlank { "خلص من غير ما يطبع حاجة." },
                    "I ran \"" + entry.program + "\" on " + routed.place + " in " + routed.ms + " ms.\n\n" +
                        routed.text.ifBlank { "It finished without printing anything." }
                )
            } else {
                BiText(
                    head + " ورجع بخطأ:\n\n" + routed.text,
                    "I ran \"" + entry.program + "\" on " + routed.place + " in " + routed.ms + " ms and it failed:\n\n" + routed.text
                )
            }
        }
        val dispatched = dispatch(repo, entry.program, args, limit, token)
        if (!dispatched) {
            return@withContext BiText(
                "ما قدرت أطلب تشغيل «" + entry.program + "». جرّب بعد شوي.",
                "I could not ask for \"" + entry.program + "\" to run. Try again in a moment."
            )
        }
        val run = awaitRun(repo, token)
            ?: return@withContext BiText(
                "طلب التشغيل اتبعت وما رجع جواب بوقت معقول. جرّب تاني.",
                "The run was asked for and no answer came back in time. Try again."
            )
        val result = download(repo, run, token)
            ?: return@withContext BiText(
                "التشغيل خلص وما لقيت نتيجته.",
                "The run finished and I could not find its result."
            )
        answer(entry, result)
    }

    /** The answer in his words: the exit code, what it printed, and what went wrong. */
    private fun answer(entry: Entry, result: JSONObject): BiText {
        val found = result.optBoolean("found", false)
        val code = result.optInt("exit", -1)
        val out = result.optString("stdout").trim()
        val err = result.optString("stderr").trim()
        if (!found) {
            DecisionQueue.add(
                kind = "tool",
                title = entry.title,
                what = "الأمر " + entry.program + " مش متسطّب على حاوية التشغيل",
                effect = "ما اشتغل شي، ومفيش ملفات اتغيّرت",
                onYes = "أدوّر على طريقة تانية أشغّله بيها",
                onNo = "خلّيه زي ما هو",
                payload = entry.id,
                id = "dec-cmd-" + entry.id
            )
            return BiText(
                "«" + entry.program + "» مش متسطّب على حاوية التشغيل، فما اشتغل شي. " +
                    "حطيت الطلب في قايمة قراراتك برقم dec-cmd-" + entry.id + ".",
                "\"" + entry.program + "\" is not installed on the runner, so nothing ran. " +
                    "I put the request in your decision queue as dec-cmd-" + entry.id + "."
            )
        }
        val head = if (code == 0) {
            "«" + entry.program + "» خلص بنجاح (كود ٠)."
        } else {
            "«" + entry.program + "» خلص بكود " + code + "."
        }
        val parts = ArrayList<String>()
        parts.add(head)
        if (out.isNotBlank()) parts.add("اللي طبعه:\n" + out.take(1500))
        if (err.isNotBlank()) parts.add("اللي كتبه على الخطأ:\n" + err.take(800))
        if (out.isBlank() && err.isBlank()) parts.add("ما طبع شي.")
        val text = parts.joinToString("\n\n")
        return BiText(text, text)
    }

    // --- the runner, four calls ------------------------------------------------------------

    private fun open(url: URL, token: String, method: String): HttpURLConnection =
        (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("Authorization", "Bearer " + token)
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "nora-app")
            connectTimeout = 20_000
            readTimeout = 40_000
            if (method != "GET") doOutput = true
        }

    private fun dispatch(repo: String, program: String, args: String, limit: Int, token: String): Boolean =
        runCatching {
            val call = open(
                URL("https://api.github.com/repos/" + repo + "/actions/workflows/nora-command.yml/dispatches"),
                token, "POST"
            )
            val body = JSONObject().apply {
                put("ref", "main")
                put(
                    "inputs",
                    JSONObject().apply {
                        put("cmd", program)
                        put("args", args)
                        put("timeout_seconds", limit.toString())
                    }
                )
            }.toString()
            call.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = call.responseCode
            call.disconnect()
            code == 204
        }.getOrDefault(false)

    private suspend fun awaitRun(repo: String, token: String): Long? {
        var waited = 0
        while (waited < 420_000) {
            delay(10_000)
            waited += 10_000
            val found = runCatching {
                val call = open(
                    URL("https://api.github.com/repos/" + repo + "/actions/workflows/nora-command.yml/runs?per_page=1"),
                    token, "GET"
                )
                val body = call.inputStream.bufferedReader().readText()
                call.disconnect()
                val runs = JSONObject(body).optJSONArray("workflow_runs") ?: JSONArray()
                if (runs.length() == 0) null else runs.getJSONObject(0)
            }.getOrNull() ?: continue
            if (found.optString("status") == "completed") return found.optLong("id")
        }
        return null
    }

    private fun download(repo: String, runId: Long, token: String): JSONObject? = runCatching {
        val list = open(URL("https://api.github.com/repos/" + repo + "/actions/runs/" + runId + "/artifacts"), token, "GET")
        val body = list.inputStream.bufferedReader().readText()
        list.disconnect()
        val artifacts = JSONObject(body).optJSONArray("artifacts") ?: JSONArray()
        if (artifacts.length() == 0) return@runCatching null
        val id = artifacts.getJSONObject(0).optLong("id")
        val zip = open(URL("https://api.github.com/repos/" + repo + "/actions/artifacts/" + id + "/zip"), token, "GET")
        var text: String? = null
        ZipInputStream(zip.inputStream).use { stream ->
            var entry = stream.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".json")) {
                    text = stream.readBytes().toString(Charsets.UTF_8)
                    break
                }
                entry = stream.nextEntry
            }
        }
        zip.disconnect()
        text?.let { JSONObject(it) }
    }.getOrNull()
}
