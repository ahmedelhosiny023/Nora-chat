package com.manzouma.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/** The two dialects she speaks. The wire value is what the server reads. */
enum class NoraDialect(val wire: String, val label: BiText) {
    SHAMI("shami", BiText("شامي", "Levantine")),
    EGYPTIAN("egyptian", BiText("مصري", "Egyptian"))
}

/** Who she is: the four things he chooses once and the server keeps. */
data class Persona(
    val name: String = "نورا",
    val dialect: NoraDialect = NoraDialect.SHAMI,
    val mood: String = "دافئة، مباشرة، خفيفة الدم",
    val voice: String = "Sulafat"
)

/**
 * Who she is, and the deep-thinking switch, on the phone.
 *
 * It lives in one file of the app's own, sealed with [NoraCipher], so the name, the dialect
 * and the mood are not readable from a copy of the phone's storage. The first launch after
 * this change reads whatever the older build left in the plain preferences, writes it here
 * sealed, and clears the old copy — nothing is lost and nothing stays behind in the clear.
 */
class PersonaStore(context: Context) {

    private val folder = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
    private val file = File(folder, "persona.json")
    private val legacy = context.getSharedPreferences("nora_chat", Context.MODE_PRIVATE)

    private var cached: State = load()

    var persona: Persona
        get() = cached.persona
        set(value) {
            cached = cached.copy(persona = value)
            save()
        }

    /** Deep thinking: off until he turns it on, and it stays on until he turns it off. */
    var deepOn: Boolean
        get() = cached.deepOn
        set(value) {
            cached = cached.copy(deepOn = value)
            save()
        }

    /** What the server last said was left of today's deep allowance. Null until it answers. */
    var deepRemaining: Int?
        get() = cached.deepRemaining
        set(value) {
            cached = cached.copy(deepRemaining = value)
            save()
        }

    /** The day the remaining count belongs to, so yesterday's number is never shown today. */
    var deepDay: String?
        get() = cached.deepDay
        set(value) {
            cached = cached.copy(deepDay = value)
            save()
        }

    private data class State(
        val persona: Persona = Persona(),
        val deepOn: Boolean = false,
        val deepRemaining: Int? = null,
        val deepDay: String? = null
    )

    private fun load(): State {
        val fromFile = runCatching {
            if (!file.isFile) return@runCatching null
            val bytes = file.readBytes()
            if (bytes.isEmpty()) return@runCatching null
            val text = if (NoraCipher.isSealed(bytes)) {
                String(NoraCipher.open(bytes), Charsets.UTF_8)
            } else {
                String(bytes, Charsets.UTF_8)
            }
            JSONObject(text)
        }.getOrNull()
        if (fromFile != null) return read(fromFile)
        // The file is there and could not be opened or read: keep it before anything writes
        // over it, then fall back to what the older build left, then to her defaults. Her name,
        // dialect and mood are his choices, and a key that is gone must not erase them quietly.
        if (file.isFile && file.length() > 0L) keepUnreadable()
        return migrate()
    }

    /** The unreadable file, copied aside once. Never deletes the original. */
    private fun keepUnreadable() {
        runCatching {
            val copy = File(folder, "persona.unreadable-" + System.currentTimeMillis() + ".json")
            if (!copy.exists()) file.copyTo(copy, overwrite = true)
        }
    }

    /** What the older build kept in the plain preferences, moved over once. */
    private fun migrate(): State {
        val name = legacy.getString(KEY_NAME, null) ?: return State()
        val migrated = State(
            persona = Persona(
                name = name,
                dialect = runCatching {
                    NoraDialect.valueOf(
                        legacy.getString(KEY_DIALECT, null) ?: NoraDialect.SHAMI.name
                    )
                }.getOrDefault(NoraDialect.SHAMI),
                mood = legacy.getString(KEY_MOOD, null) ?: Persona().mood,
                voice = legacy.getString(KEY_VOICE, null) ?: Persona().voice
            ),
            deepOn = legacy.getBoolean(KEY_DEEP, false),
            deepRemaining = legacy.getInt(KEY_DEEP_LEFT, -1).takeIf { it >= 0 },
            deepDay = legacy.getString(KEY_DEEP_DAY, null)
        )
        cached = migrated
        save()
        legacy.edit().clear().apply()
        return migrated
    }

    private fun read(json: JSONObject): State = State(
        persona = Persona(
            name = json.optString("name", Persona().name),
            dialect = runCatching { NoraDialect.valueOf(json.optString("dialect")) }
                .getOrDefault(NoraDialect.SHAMI),
            mood = json.optString("mood", Persona().mood),
            voice = json.optString("voice", Persona().voice)
        ),
        deepOn = json.optBoolean("deepOn", false),
        deepRemaining = json.optInt("deepRemaining", -1).takeIf { it >= 0 },
        deepDay = json.optString("deepDay").takeIf { it.isNotBlank() && it != "null" }
    )

    private fun save() {
        val json = JSONObject().apply {
            put("name", cached.persona.name)
            put("dialect", cached.persona.dialect.name)
            put("mood", cached.persona.mood)
            put("voice", cached.persona.voice)
            put("deepOn", cached.deepOn)
            put("deepRemaining", cached.deepRemaining ?: -1)
            put("deepDay", cached.deepDay ?: JSONObject.NULL)
        }
        try {
            AtomicFile.write(file) { NoraCipher.seal(json.toString().toByteArray(Charsets.UTF_8)) }
        } catch (error: Exception) {
            // A save that fails leaves the last good file in place; the next change tries
            // again. Nothing about her is written anywhere else.
            android.util.Log.w("Nora", "persona save failed", error)
        }
    }

    private companion object {
        const val KEY_NAME = "persona_name"
        const val KEY_DIALECT = "persona_dialect"
        const val KEY_MOOD = "persona_mood"
        const val KEY_VOICE = "persona_voice"
        const val KEY_DEEP = "deep_on"
        const val KEY_DEEP_LEFT = "deep_left"
        const val KEY_DEEP_DAY = "deep_day"
    }
}
