package com.manzouma.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One thing she keeps about him: what it says, where it came from, and when. */
data class MemoryFact(
    val id: String,
    val text: String,
    val source: String,
    val at: Long
)

/**
 * What she remembers, on the phone.
 *
 * One sealed file under the app's own folder, rewritten whole on every change, so a change
 * either lands or it does not. The newest facts are what she is given with each message; the
 * rest stay on the phone. The file is also what the Drive mirror copies out, so the two
 * copies always say the same thing.
 */
class MemoryStore(context: Context) {

    private val folder = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
    private val file = File(folder, "memory.json")
    private val lock = Any()
    private var facts: MutableList<MemoryFact> = load()
    private var idSeq = 0

    /** Everything she keeps, newest first. */
    fun all(): List<MemoryFact> = synchronized(lock) { facts.sortedByDescending { it.at } }

    /** A fact she did not already have. Null when it was already there or too thin. */
    fun add(text: String, source: String, at: Long = System.currentTimeMillis()): MemoryFact? =
        synchronized(lock) {
            val clean = text.trim().replace(Regex("\\s+"), " ")
            if (clean.length < 3) return null
            if (facts.any { same(it.text, clean) }) return null
            val fact = MemoryFact(nextId(at), clean, source, at)
            facts.add(fact)
            trim()
            save()
            fact
        }

    fun remove(id: String): Boolean = synchronized(lock) {
        val gone = facts.removeAll { it.id == id }
        if (gone) save()
        gone
    }

    /** The facts whose words carry what he said, newest first. */
    fun find(words: String): List<MemoryFact> {
        val needle = key(words)
        if (needle.isBlank()) return emptyList()
        return all().filter { key(it.text).contains(needle) }
    }

    /** The facts that go up with one message: the newest, and no more. */
    fun forRequest(limit: Int = REQUEST_LIMIT): List<String> = all().take(limit).map { it.text }

    /** The copy that lives in Drive: plain words, so he can open it there and read it. */
    fun toJson(): String = synchronized(lock) {
        val array = JSONArray()
        all().forEach { fact ->
            array.put(
                JSONObject().apply {
                    put("text", fact.text)
                    put("source", fact.source)
                    put("at", fact.at)
                }
            )
        }
        array.toString(2)
    }

    /** A new phone, or a reinstall: the Drive copy comes back into the phone. */
    fun mergeFrom(json: String): Int = synchronized(lock) {
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return 0
        var added = 0
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val text = item.optString("text").trim()
            if (text.isBlank() || facts.any { same(it.text, text) }) continue
            val at = item.optLong("at", System.currentTimeMillis())
            facts.add(
                MemoryFact(
                    id = nextId(at),
                    text = text,
                    source = item.optString("source", "من الدريف"),
                    at = at
                )
            )
            added += 1
        }
        if (added > 0) {
            trim()
            save()
        }
        added
    }

    fun clear() = synchronized(lock) {
        facts.clear()
        save()
    }

    private fun trim() {
        if (facts.size <= MAX_FACTS) return
        facts = facts.sortedByDescending { it.at }.take(MAX_FACTS).toMutableList()
    }

    /**
     * An id for a new fact that cannot collide with one kept in the same millisecond.
     *
     * The id is what a delete names. Two facts kept back to back - a fact and the copy coming
     * back from Drive - used to be able to share one, and deleting one deleted both.
     */
    private fun nextId(at: Long): String {
        idSeq += 1
        return "mem-" + at + "-" + idSeq
    }

    /** Two facts are the same when they say the same thing, however he typed it. */
    private fun same(a: String, b: String): Boolean = key(a) == key(b)

    private fun key(text: String): String = text
        .replace(Regex("[\\u064B-\\u0652\\u0670\\u0640]"), "")
        .replace(Regex("[\\u060C\\u061B\\u061F.,!?]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .lowercase()

    private fun load(): MutableList<MemoryFact> {
        if (!file.isFile) return mutableListOf()
        val text = runCatching {
            val bytes = file.readBytes()
            if (NoraCipher.isSealed(bytes)) String(NoraCipher.open(bytes), Charsets.UTF_8)
            else String(bytes, Charsets.UTF_8)
        }.getOrNull()
        // A file that is there but cannot be opened or read - a keystore key that is gone, a
        // damaged file - is copied aside before anything can save over it. Losing what she
        // remembers because it could not be read is the loss he cannot undo.
        if (text.isNullOrBlank()) {
            keepUnreadable()
            return mutableListOf()
        }
        val array = runCatching { JSONArray(text) }.getOrNull()
        if (array == null) {
            keepUnreadable()
            return mutableListOf()
        }
        return (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                MemoryFact(
                    id = item.optString("id"),
                    text = item.optString("text"),
                    source = item.optString("source"),
                    at = item.optLong("at")
                )
            }.getOrNull()?.takeIf { it.text.isNotBlank() && it.id.isNotBlank() }
        }.toMutableList()
    }

    /** The unreadable file, copied aside once. Never deletes the original. */
    private fun keepUnreadable() {
        runCatching {
            val copy = File(folder, "memory.unreadable-" + System.currentTimeMillis() + ".json")
            if (!copy.exists()) file.copyTo(copy, overwrite = true)
        }
    }

    private fun save() {
        val array = JSONArray()
        facts.forEach { fact ->
            array.put(
                JSONObject().apply {
                    put("id", fact.id)
                    put("text", fact.text)
                    put("source", fact.source)
                    put("at", fact.at)
                }
            )
        }
        AtomicFile.write(file) { NoraCipher.seal(array.toString().toByteArray(Charsets.UTF_8)) }
    }

    private companion object {
        const val MAX_FACTS = 400
        const val REQUEST_LIMIT = 40
    }
}
