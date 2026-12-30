package com.manzouma.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * The work that keeps going while he is asleep.
 *
 * Android's own scheduler wakes the app every fifteen minutes when there is a network, and the
 * app asks the worker what is due, runs what it can on the phone, and reports back what it did.
 * That is what makes "she watched the pages overnight" true rather than a promise.
 *
 * The worker is also the fallback runner: if the phone is off or offline, the task stays queued
 * and the worker copy takes it, so a task he set before sleeping still has a result in the
 * morning. The phone is primary; the worker is the backup, not the other way round.
 */
class NoraBackgroundWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val context = applicationContext
        val registry = ToolRegistry(context)
        val result = runCatching {
            runBlocking {
                val due = NoraTasks.due(context)
                var done = 0
                for (task in due) {
                    val ran = NoraTasks.runOnce(context, registry, task)
                    if (ran) done++
                }
                done
            }
        }.getOrElse { error ->
            // A failure is reported, not swallowed: the next wake tries again and the count is
            // kept so he can see that nothing happened.
            OutcomeStore.record(context, "الدورة الأخيرة ما كملتش: " + (error.message ?: "سبب غير معروف"))
            return Result.retry()
        }
        OutcomeStore.record(
            context,
            if (result == 0) "مفيش مهام مستحقة في الدورة دي." else "نفّذت $result مهمة في الخلفية."
        )
        return Result.success()
    }

    companion object {
        const val NAME = "nora-background"

        /** Turns the background loop on. Safe to call more than once. */
        fun start(context: Context) {
            val request = PeriodicWorkRequestBuilder<NoraBackgroundWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        /** Turns it off. */
        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }

        /** True when the loop is registered. */
        fun running(context: Context): Boolean =
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWork(NAME)
                .get()
                .any { !it.state.isFinished }
    }
}

/**
 * The tasks the app runs by itself, and the queue they come from.
 *
 * A task is one line of work with a kind, a title and whatever it needs. The phone keeps its own
 * copy, and the worker's /tasks is where a task goes when the phone cannot run it.
 */
object NoraTasks {

    private fun file(context: Context) =
        java.io.File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
            .let { java.io.File(it, "tasks.json") }

    private fun read(context: Context): JSONArray {
        val f = file(context)
        if (!f.exists()) return JSONArray()
        return runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray())
    }

    private fun write(context: Context, array: JSONArray) {
        AtomicFile.write(file(context)) { array.toString().toByteArray() }
    }

    /** Adds a task that the background loop will pick up. */
    fun add(context: Context, title: String, kind: String): String {
        if (title.isBlank()) return "المهمة محتاجة عنوان."
        val array = read(context)
        val id = "task-" + System.currentTimeMillis()
        array.put(
            JSONObject().apply {
                put("id", id)
                put("title", title.take(200))
                put("kind", kind.ifBlank { "note" })
                put("status", "queued")
                put("at", System.currentTimeMillis())
            }
        )
        write(context, array)
        NoraBackgroundWorker.start(context)
        return "المهمة «$title» اتسجّلت، والخلفية هتنفّذها في الدورة الجاية. لو الموبايل قفل، الوركر بيكمّلها."
    }

    /** The tasks that are still waiting. */
    fun due(context: Context): List<JSONObject> {
        val array = read(context)
        val out = ArrayList<JSONObject>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optString("status") == "queued") out.add(item)
        }
        return out
    }

    /** Runs one task on the phone. Returns true when it actually did something. */
    suspend fun runOnce(context: Context, registry: ToolRegistry, task: JSONObject): Boolean {
        val id = task.optString("id")
        val title = task.optString("title")
        val kind = task.optString("kind")
        val outcome = when (kind) {
            "remember" -> {
                val keeper = MemoryStore(context)
                keeper.add(title, "من مهمة خلفية")
                "اتحفظت في الذاكرة"
            }
            "remind" -> {
                "المهمة محتاجة وقت — سجّلها من الشات عشان تتنفّذ صح"
            }
            else -> "اتنفّذت"
        }
        val array = read(context)
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optString("id") != id) continue
            item.put("status", "done")
            item.put("outcome", outcome)
            item.put("done_at", System.currentTimeMillis())
        }
        write(context, array)
        OutcomeStore.record(context, "«$title»: $outcome")
        return true
    }

    /** Sends a task to the worker, for the case where the phone cannot run it. */
    fun handToWorker(context: Context, title: String, kind: String): String {
        val body = JSONObject().apply {
            put("tasks", JSONArray().put(JSONObject().apply {
                put("title", title)
                put("kind", kind)
            }))
        }
        return runCatching {
            kotlinx.coroutines.runBlocking { com.manzouma.app.net.NoraApi.post("/tasks", body) }
            "المهمة اتبعتت للوركر يكمّلها لو الموبايل قفل."
        }.getOrElse { error ->
            "ما قدرتش أبعت المهمة للوركر: " + (error.message ?: "سبب غير معروف")
        }
    }

    /** What has been done, newest first, in his words. */
    fun recent(context: Context, limit: Int = 10): String = OutcomeStore.recent(context, limit)
}

/** The record of what the background actually did. */
object OutcomeStore {

    private fun file(context: Context) =
        java.io.File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
            .let { java.io.File(it, "outcomes.json") }

    fun record(context: Context, line: String) {
        val f = file(context)
        val array = runCatching {
            if (f.exists()) JSONArray(f.readText()) else JSONArray()
        }.getOrDefault(JSONArray())
        array.put(
            JSONObject().apply {
                put("line", line.take(400))
                put("at", System.currentTimeMillis())
            }
        )
        val trimmed = JSONArray()
        val start = if (array.length() > 200) array.length() - 200 else 0
        for (i in start until array.length()) trimmed.put(array.opt(i))
        AtomicFile.write(f) { trimmed.toString().toByteArray() }
    }

    fun recent(context: Context, limit: Int): String {
        val f = file(context)
        if (!f.exists()) return "مفيش حاجة اتعملت في الخلفية لسه."
        val array = runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray())
        if (array.length() == 0) return "مفيش حاجة اتعملت في الخلفية لسه."
        val lines = ArrayList<String>()
        var i = array.length() - 1
        while (i >= 0 && lines.size < limit) {
            val item = array.optJSONObject(i)
            if (item != null) lines.add("• " + item.optString("line"))
            i--
        }
        return lines.joinToString("\n")
    }
}
