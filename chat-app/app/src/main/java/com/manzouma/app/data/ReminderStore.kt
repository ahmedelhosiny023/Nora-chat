package com.manzouma.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One thing she is to remind him of, at a time the phone keeps. */
data class Reminder(
    val id: String,
    val text: String,
    val at: Long,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * The reminders, on the phone.
 *
 * One sealed file, rewritten whole on every change, the same way the thread and the memory
 * are kept. Nothing here decides when to ring: [Reminders] sets the phone's own alarm, and
 * this file is what survives a restart so the alarms can be set again.
 */
class ReminderStore(context: Context) {

    private val folder = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
    private val file = File(folder, "reminders.json")
    private val lock = Any()
    private var items: MutableList<Reminder> = load()

    /** The ones still to come first, soonest at the top, then the ones already done. */
    fun all(): List<Reminder> = synchronized(lock) {
        items.sortedWith(compareBy({ it.done }, { it.at }))
    }

    fun upcoming(): List<Reminder> = all().filter { !it.done }

    fun add(text: String, at: Long): Reminder? = synchronized(lock) {
        val clean = text.trim()
        if (clean.isBlank() || at <= 0L) return null
        val reminder = Reminder("rem-$at-" + items.size, clean, at)
        items.add(reminder)
        save()
        reminder
    }

    fun done(id: String) = synchronized(lock) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            items[index] = items[index].copy(done = true)
            save()
        }
    }

    fun remove(id: String) = synchronized(lock) {
        if (items.removeAll { it.id == id }) save()
    }

    fun clear() = synchronized(lock) {
        items.clear()
        save()
    }

    private fun load(): MutableList<Reminder> {
        if (!file.isFile) return mutableListOf()
        val text = runCatching {
            val bytes = file.readBytes()
            if (NoraCipher.isSealed(bytes)) String(NoraCipher.open(bytes), Charsets.UTF_8)
            else String(bytes, Charsets.UTF_8)
        }.getOrNull().orEmpty()
        if (text.isBlank()) return mutableListOf()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return mutableListOf()
        return (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                Reminder(
                    id = item.optString("id"),
                    text = item.optString("text"),
                    at = item.optLong("at"),
                    done = item.optBoolean("done", false),
                    createdAt = item.optLong("createdAt")
                )
            }.getOrNull()?.takeIf { it.id.isNotBlank() && it.text.isNotBlank() }
        }.toMutableList()
    }

    private fun save() {
        val array = JSONArray()
        items.forEach { reminder ->
            array.put(
                JSONObject().apply {
                    put("id", reminder.id)
                    put("text", reminder.text)
                    put("at", reminder.at)
                    put("done", reminder.done)
                    put("createdAt", reminder.createdAt)
                }
            )
        }
        AtomicFile.write(file) { NoraCipher.seal(array.toString().toByteArray(Charsets.UTF_8)) }
    }
}
