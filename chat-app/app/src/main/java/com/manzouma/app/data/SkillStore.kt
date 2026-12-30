package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.chat.Skill
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The routines the app has learned, on the phone.
 *
 * One file, rewritten whole on every change, the same way the thread and the memory are kept.
 * A routine is written when the same kind of task has been seen twice ([Skills.worthLearning])
 * and he is told it was written; nothing is ever pre-filled with a guess, and nothing here runs
 * on its own until a message matches it.
 */
class SkillStore(context: Context) {

    private val folder = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
    private val file = File(folder, "skills.json")
    private val lock = Any()
    private var items: MutableList<Skill> = load()

    fun all(): List<Skill> = synchronized(lock) { items.toList() }

    /** Writes a routine, or replaces the one with the same name. Null when it is not usable. */
    fun put(skill: Skill): Skill? = synchronized(lock) {
        if (skill.name.isBlank() || skill.triggers.isEmpty() || skill.command.isBlank()) return null
        items.removeAll { it.name == skill.name }
        items.add(skill)
        save()
        skill
    }

    fun remove(name: String) = synchronized(lock) {
        if (items.removeAll { it.name == name }) save()
    }

    private fun save() {
        val array = JSONArray()
        items.forEach { skill ->
            array.put(JSONObject().apply {
                put("name", skill.name)
                put("triggers", JSONArray(skill.triggers))
                put("command", skill.command)
                put("args", JSONArray(skill.args))
                put("learnedFrom", skill.learnedFrom)
            })
        }
        AtomicFile.write(file) { array.toString().toByteArray() }
    }

    private fun load(): MutableList<Skill> {
        val text = runCatching { file.readText() }.getOrNull().orEmpty()
        if (text.isBlank()) return mutableListOf()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return mutableListOf()
        val list = mutableListOf<Skill>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val triggers = item.optJSONArray("triggers")?.let { raw ->
                (0 until raw.length()).mapNotNull { raw.optString(it).takeIf { word -> word.isNotBlank() } }
            }.orEmpty()
            val args = item.optJSONArray("args")?.let { raw ->
                (0 until raw.length()).map { raw.optString(it) }
            }.orEmpty()
            val skill = Skill(
                name = item.optString("name"),
                triggers = triggers,
                command = item.optString("command"),
                args = args,
                learnedFrom = item.optInt("learnedFrom", 2)
            )
            if (skill.name.isNotBlank() && skill.triggers.isNotEmpty() && skill.command.isNotBlank()) list.add(skill)
        }
        return list
    }
}
