package com.manzouma.app.data

import java.io.File
import org.json.JSONObject

/**
 * The record of a tool that should have been reachable and was not.
 *
 * The trimmed request is the one change that can silently take a capability away, so its
 * failure mode is watched instead of assumed: when an answer says it cannot do something, the
 * message, what kind of message it was, and the tools that travelled are written down. The next
 * chooser is then fixed from his real usage rather than from our guesses.
 *
 * It is a bounded file on the phone, last [KEEP] entries, one JSON object per line. Nothing is
 * uploaded anywhere.
 */
object ChooserLog {

    const val KEEP = 200

    /** The phrases an answer uses when a tool it wanted was not there. */
    private val MISSES = listOf(
        "ما عندي أداة", "مش عندي أداة", "ما بقدر", "ما فيني", "مش قادر", "مش متاح",
        "ما بزبط", "ما ينفع", "i can't", "i cannot", "not able", "no tool"
    )

    fun looksLikeMiss(answer: String): Boolean {
        val lowered = answer.lowercase()
        return MISSES.any { lowered.contains(it) }
    }

    /** One line for one suspected miss. Never throws: a log must not break a conversation. */
    fun record(folder: File, message: String, intent: String, tools: List<String>, answer: String) {
        runCatching {
            folder.mkdirs()
            val file = File(folder, "chooser-misses.jsonl")
            val line = JSONObject().apply {
                put("at", System.currentTimeMillis())
                put("message", message.take(300))
                put("intent", intent)
                put("tools", tools.joinToString(",").take(1200))
                put("answer", answer.take(300))
            }.toString()
            val kept = if (file.isFile) file.readLines().takeLast(KEEP - 1) else emptyList()
            AtomicFile.write(file) { ((kept + line).joinToString("\n") + "\n").toByteArray() }
        }
    }

    /** Where it lives, for the report and for reading it. */
    fun path(folder: File): String = File(folder, "chooser-misses.jsonl").absolutePath
}
