package com.manzouma.app.data

import com.manzouma.app.voice.VoiceLog

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Her voice, her dialect and her manner — chosen by him, kept on his phone.
 *
 * The default is the on-device model: the one that runs on the phone with no network, which is
 * the voice he chose. The Gemini voices are alternatives he can switch to by saying so, and
 * switching to one never quietly replaces the local model — it is a choice he makes and can
 * undo with one sentence.
 *
 * The settings live in the app's own folder, next to the rest of his settings, so a restart or a
 * new chat does not lose them. The list of voices comes from the voice engine the app uses, not
 * from a list written here.
 */
class VoiceSettings(private val context: Context) {

    private val file: File by lazy {
        File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
            .let { File(it, "voice.json") }
    }

    private fun load(): JSONObject = runCatching {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }.getOrDefault(JSONObject())

    private fun save(data: JSONObject) {
        AtomicFile.write(file) { data.toString().toByteArray() }
    }

    /**
     * The local model's own voices, read from the model's metadata file on the phone.
     * The list is the engine's, not a list written here: if the model changes, this follows it.
     */
    fun localVoices(): List<String> {
        val meta = runCatching { com.manzouma.app.voice.VoiceModels.files(context).meta }.getOrNull()
            ?: return listOf(com.manzouma.app.voice.VocaTts.DEFAULT_VOICE)
        if (!meta.exists()) return listOf(com.manzouma.app.voice.VocaTts.DEFAULT_VOICE)
        return runCatching {
            val array = JSONObject(meta.readText()).getJSONArray("voices")
            (0 until array.length()).map { array.getString(it) }
        }.getOrElse { listOf(com.manzouma.app.voice.VocaTts.DEFAULT_VOICE) }
    }

    /** The cloud voices, from the worker's own list. Empty when it cannot be reached. */
    suspend fun cloudVoices(): List<Pair<String, String>> = runCatching {
        val answer = com.manzouma.app.net.NoraApi.get("/voices")
        val array = answer.optJSONArray("voices") ?: JSONArray()
        val out = ArrayList<Pair<String, String>>()
        for (i in 0 until array.length()) {
            val voice = array.optJSONObject(i) ?: continue
            out.add(voice.optString("id") to voice.optString("gender"))
        }
        out
    }.getOrDefault(emptyList())

    /**
     * The rule, in one place: what he chose is what she uses.
     *
     * On every launch the stored choice wins over anything built in. The built-in values below
     * are only the starting point for a phone that has never been told otherwise — the local
     * model, Shami dialect, her own name and manner. Nothing in the app resets a stored choice:
     * there is no code path that writes the defaults back over a value he set.
     */
    fun effective(): JSONObject {
        val data = load()
        val stored = data.has("source") || data.has("dialect") || data.has("voice")
        return JSONObject().apply {
            put("source", data.optString("source", DEFAULT_SOURCE))
            put("voice", data.optString("voice", ""))
            put("dialect", data.optString("dialect", DEFAULT_DIALECT))
            put("name", data.optString("name", DEFAULT_NAME))
            put("manner", data.optString("manner", DEFAULT_MANNER))
            put("language", data.optString("language", DEFAULT_LANGUAGE))
            put("stored", stored)
        }
    }

    /** What is set now. */
    fun state(): JSONObject = JSONObject().apply {
        val data = load()
        put("source", data.optString("source", "local"))
        put("voice", data.optString("voice", ""))
        put("dialect", data.optString("dialect", "شامي"))
        put("name", data.optString("name", "نورا"))
        put("manner", data.optString("manner", "دافية ومباشرة"))
        put("language", data.optString("language", "ar"))
    }

    /**
     * What the app actually speaks with, for the settings row: the engine, and the voice inside
     * it. The row used to be the fixed word «سولافات» - a voice-over voice from the worker's
     * list that nothing on the phone speaks with - so the sheet told him Sulafat while the
     * on-device model was reading (30 Dec).
     *
     * The engine is "local" unless he has chosen otherwise, and the local voice is the model's
     * own: his stored choice if he made one, otherwise the model's first voice.
     */
    fun speaksWith(): Pair<String, String> {
        val data = state()
        val local = data.optString("source") != "cloud"
        val voice = data.optString("voice").ifBlank {
            if (local) localVoices().firstOrNull().orEmpty() else ""
        }
        return (if (local) "local" else "cloud") to voice
    }

    /** One line he can read back. */
    fun describe(): String {
        val data = state()
        val source = if (data.optString("source") == "local") "الموديل المحلي على التلفون" else "صوت Gemini"
        val voice = data.optString("voice").ifBlank { "الافتراضي" }
        return "الصوت: $voice من $source — اللهجة: " + data.optString("dialect") +
            " — الاسم: " + data.optString("name") + " — الطريقة: " + data.optString("manner") +
            " — اللغة: " + data.optString("language")
    }

    /** Switches to the local model, which is the default. */
    fun useLocal(voice: String): String {
        val data = load()
        val available = localVoices()
        val chosen = voice.ifBlank { available.firstOrNull().orEmpty() }
        if (chosen.isNotBlank() && available.isNotEmpty() && !available.contains(chosen)) {
            return "الصوت «$chosen» مش من أصوات الموديل المحلي. المتاح: " + available.joinToString("، ")
        }
        data.put("source", "local")
        data.put("voice", chosen)
        save(data)
        return "رجّعت الصوت للموديل المحلي" + (if (chosen.isBlank()) "." else ": $chosen.")
    }

    /** Switches to one of the cloud voices he names. */
    suspend fun useCloud(voice: String): String {
        if (voice.isBlank()) return "محتاج اسم الصوت."
        val available = cloudVoices()
        if (available.isEmpty()) return "ما قدرتش أجيب قايمة أصوات Gemini دلوقتي — الصوت لسه زي ما هو."
        val match = available.firstOrNull { it.first.equals(voice, ignoreCase = true) }
            ?: return "الصوت «$voice» مش في القايمة. المتاح: " + available.joinToString("، ") { it.first }
        val data = load()
        data.put("source", "cloud")
        data.put("voice", match.first)
        save(data)
        return "غيّرت الصوت لـ" + match.first + " (" + match.second + ") من Gemini. لو عايز ترجع للمحلي، قول كده."
    }

    /**
     * The voice he picked from the one list: the phone's own model or a Gemini voice.
     * Written as it is - the list is the app's own, and nothing here overrides his choice.
     */
    fun choose(engine: String, voice: String): String {
        if (voice.isBlank()) return "محتاج اسم الصوت."
        val data = load()
        data.put("source", if (engine == "cloud") "cloud" else "local")
        data.put("voice", voice.trim())
        save(data)
        return "الصوت بقى: " + voice.trim()
    }

    /** Dialect, name, manner and language: his words, kept as his words. */
    fun setStyle(dialect: String?, name: String?, manner: String?, language: String?): String {
        val data = load()
        if (!dialect.isNullOrBlank()) data.put("dialect", dialect.trim())
        if (!name.isNullOrBlank()) data.put("name", name.trim())
        if (!manner.isNullOrBlank()) data.put("manner", manner.trim())
        if (!language.isNullOrBlank()) data.put("language", language.trim())
        save(data)
        return "تمام — " + describe()
    }

    companion object {
        /** The starting point only: a phone that has never stored a choice. */
        const val DEFAULT_SOURCE = "local"
        const val DEFAULT_DIALECT = "شامي"
        const val DEFAULT_NAME = "نورا"
        const val DEFAULT_MANNER = "دافية ومباشرة"
        const val DEFAULT_LANGUAGE = "ar"

        @Volatile
        private var shared: VoiceSettings? = null

        fun of(context: Context): VoiceSettings =
            shared ?: synchronized(this) {
                shared ?: VoiceSettings(context.applicationContext).also { shared = it }
            }

        /**
         * Tests only: Robolectric hands each test its own application, and with it its own
         * folder, so a reader cached from the previous test would look in the wrong place.
         */
        internal fun resetForTests() {
            shared = null
        }
    }
}

/** The voice tools: what she sounds like, changed by his word. */
object VoiceTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "voice_state", "صوت نورا",
            "بيقول صوتها الحالي: المحلي ولا Gemini، واللهجة والاسم والطريقة",
            ToolKind.PHONE, "voice_state", emptyList(), returns = "text"
        ),
        ToolSpec(
            "voice_local", "رجّع الصوت المحلي",
            "بيرجّع الصوت للموديل المحلي اللي على التلفون — ده الافتراضي",
            ToolKind.PHONE, "voice_local",
            listOf(ToolInput("voice", "text", false)), returns = "text"
        ),
        ToolSpec(
            "voice_cloud", "غيّر لصوت Gemini",
            "بيغيّر الصوت لواحد من أصوات Gemini، من القايمة اللي بترجع من المحرك",
            ToolKind.PHONE, "voice_cloud",
            listOf(ToolInput("voice", "text")), returns = "text"
        ),
        ToolSpec(
            "voice_style", "اللهجة والاسم والطريقة",
            "بيغيّر اللهجة أو الاسم أو طريقة الكلام أو اللغة، وبتفضل محفوظة بعد إعادة التشغيل",
            ToolKind.PHONE, "voice_style",
            listOf(
                ToolInput("dialect", "text", false),
                ToolInput("name", "text", false),
                ToolInput("manner", "text", false),
                ToolInput("language", "text", false)
            ),
            returns = "text"
        ),
        ToolSpec(
            "voice_list", "أصوات متاحة",
            "بيعرض أصوات الموديل المحلي وأصوات Gemini المتاحة",
            ToolKind.PHONE, "voice_list", emptyList(), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        val context = appContext ?: return@runBlocking BiText("محتاج سياق التطبيق.", "I need the app context.")
        val settings = VoiceSettings.of(context)
        when (target) {
            "voice_state" -> {
                val line = settings.describe()
                BiText(line, line)
            }
            "voice_local" -> {
                val line = settings.useLocal(values["voice"].orEmpty())
                BiText(line, line)
            }
            "voice_cloud" -> {
                val line = settings.useCloud(values["voice"].orEmpty())
                BiText(line, line)
            }
            "voice_style" -> {
                val line = settings.setStyle(
                    values["dialect"], values["name"], values["manner"], values["language"]
                )
                BiText(line, line)
            }
            "voice_list" -> {
                val local = settings.localVoices()
                val cloud = settings.cloudVoices()
                val text = "أصوات الموديل المحلي: " +
                    (if (local.isEmpty()) "مش مقروءة دلوقتي" else local.joinToString("، ")) +
                    "\nأصوات Gemini: " +
                    (if (cloud.isEmpty()) "مش متاحة دلوقتي" else cloud.joinToString("، ") { it.first + " (" + it.second + ")" })
                BiText(text, text)
            }
            // His rule: the chat is not a console. An internal tool name never reaches him -
            // it goes to nora/voice.log, and he hears the honest sentence instead.
            else -> {
                appContext?.let { VoiceLog.note(it, "unknown voice tool: " + target) }
                BiText(
                    "ما عندي هالقدرة بالصوت، ومش مشكلة ربط حساب. أقدر أكتبها وأركّبها في التطبيق.",
                    "I do not have that voice capability; it is not a connection problem. I can write it into the app."
                )
            }
        }
    }
}
