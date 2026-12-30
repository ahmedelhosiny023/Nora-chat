package com.manzouma.app.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Several jobs at once (plan item 92): he hands over a few tasks together, each one runs on its
 * own, and each one's state is written down as it goes — so he can ask where they are at any
 * moment, and they keep going after he closes the app.
 *
 * The state is the record, not a claim: a job is only «خلص» when the work itself returned, and
 * a failure keeps its reason.
 */
object ParallelJobs {

    @Volatile
    private var appContext: Context? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun file(): File? {
        val context = appContext ?: return null
        val dir = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
        return File(dir, "parallel-jobs.json")
    }

    private fun load(): JSONArray = runCatching {
        val file = file() ?: return JSONArray()
        if (file.exists()) JSONArray(file.readText()) else JSONArray()
    }.getOrDefault(JSONArray())

    private fun save(array: JSONArray) {
        file()?.let { AtomicFile.write(it) { array.toString().toByteArray() } }
    }

    /** One job: what it is called, what it runs, and where it has got to. */
    class Job(
        val id: String,
        val title: String,
        val command: String,
        val args: String,
        val state: String,
        val note: String
    )

    fun jobs(): List<Job> {
        val array = load()
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { item ->
                Job(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    command = item.optString("command"),
                    args = item.optString("args"),
                    state = item.optString("state"),
                    note = item.optString("note")
                )
            }
        }
    }

    /**
     * Starts one job per line: «العنوان :: البرنامج :: الوسائط». Returns as soon as they are
     * all written down and started, so he is not held waiting for them.
     */
    fun start(spec: String): BiText {
        val lines = spec.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return BiText("محتاجة مهمة واحدة على الأقل.", "I need at least one job.")
        }
        val array = load()
        val started = ArrayList<String>()
        // The id, the program and its arguments, kept here so nothing has to be found again
        // by position after the file is written.
        val work = ArrayList<Triple<String, String, String>>()
        lines.forEach { line ->
            val parts = line.split("::").map { it.trim() }
            val title = parts.getOrElse(0) { "مهمة" }.ifBlank { "مهمة" }
            val command = parts.getOrElse(1) { "" }
            val args = parts.getOrElse(2) { "" }
            val id = "job-" + System.currentTimeMillis() + "-" + (array.length() + 1)
            array.put(
                JSONObject().apply {
                    put("id", id)
                    put("title", title)
                    put("command", command)
                    put("args", args)
                    put("state", "queued")
                    put("note", "")
                }
            )
            started.add(title)
            work.add(Triple(id, command, args))
        }
        // Written down first, then started: a job that ran before it was recorded would be a
        // job nobody can find later.
        save(array)
        work.forEach { (id, command, args) ->
            if (command.isNotBlank()) {
                scope.launch { execute(id, command, args) }
            } else {
                mark(id, "failed", "مفيش برنامج للتنفيذ")
            }
        }
        val line = "بدأت " + started.size + " مهمة، كل واحدة بتشتغل لوحدها: " + started.joinToString("، ")
        return BiText(line, line)
    }

    /** The state of every job, oldest first. */
    fun state(): BiText {
        val all = jobs()
        if (all.isEmpty()) {
            return BiText("مفيش مهام متوازية اتسجلت.", "No parallel jobs are recorded.")
        }
        val text = all.joinToString("\n") { job ->
            job.title + ": " + when (job.state) {
                "queued" -> "في الطابور"
                "running" -> "شغالة"
                "done" -> "خلصت"
                "failed" -> "فشلت" + (if (job.note.isBlank()) "" else " (" + job.note + ")")
                else -> job.state
            }
        }
        return BiText(text, text)
    }

    /** The one place a job's state changes, so the file and the answer never disagree. */
    fun mark(id: String, state: String, note: String = "") {
        val array = load()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (item.optString("id") != id) continue
            item.put("state", state)
            if (note.isNotBlank()) item.put("note", note.take(200))
            item.put("at", System.currentTimeMillis())
        }
        save(array)
    }

    private suspend fun execute(id: String, command: String, args: String) {
        mark(id, "running")
        val outcome = runCatching {
            CommandTools.run(command, mapOf("args" to args))
        }.getOrNull()
        if (outcome == null) {
            mark(id, "failed", "ما اشتغلتش")
        } else {
            mark(id, "done", outcome.ar.lineSequence().firstOrNull().orEmpty())
        }
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "jobs_parallel", "شغّل مهام بالتوازي",
            "بتاخد كذا مهمة مرة وحدة، كل واحدة بتشتغل لوحدها، وبترجّع فوراً من غير ما تستنى",
            ToolKind.PHONE, "jobs_parallel",
            listOf(ToolInput("jobs", "text")), returns = "text"
        ),
        ToolSpec(
            "jobs_parallel_state", "حالة المهام",
            "بتقول كل مهمة وصلت لفين: في الطابور، شغالة، خلصت، أو فشلت وليه",
            ToolKind.PHONE, "jobs_parallel_state", emptyList(), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = when (target) {
        "jobs_parallel" -> start(values["jobs"].orEmpty())
        "jobs_parallel_state" -> state()
        else -> BiText("ما عندي أداة مهام بهذا الاسم.", "I have no jobs tool by that name.")
    }
}
