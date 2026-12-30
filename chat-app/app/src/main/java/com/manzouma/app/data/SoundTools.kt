package com.manzouma.app.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.manzouma.app.net.NoraApi
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sound effects: find one in the library, hear it, and put it on a video at a time he names.
 *
 * The library is the one already wired (Freesound, through the worker's media tools). The phone
 * does the searching, the previewing and the placing: the sound becomes an audio layer in the
 * scene spec with its own start time and gain, so the renderer mixes it at the right moment.
 *
 * Every step answers in words: what was found, what it sounds like, and where it was placed —
 * or the reason it was not.
 */
object SoundTools {

    @Volatile
    private var appContext: Context? = null

    private var player: MediaPlayer? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "sfx_find", "دوّر على مؤثر صوتي",
            "بيدوّر في مكتبة المؤثرات ويرجّع الاسم والمدة واللينك",
            ToolKind.PHONE, "sfx_find",
            listOf(ToolInput("query", "text")), returns = "text"
        ),
        ToolSpec(
            "sfx_preview", "اسمع المؤثر",
            "بيشغّل المؤثر الصوتي عشان تسمعه قبل ما يتحط",
            ToolKind.PHONE, "sfx_preview",
            listOf(ToolInput("url", "text")), returns = "text"
        ),
        ToolSpec(
            "sfx_place", "حط المؤثر على الفيديو",
            "بيحط المؤثر في الفيديو في الثانية اللي تحددها وبمستوى صوت تحدده",
            ToolKind.PHONE, "sfx_place",
            listOf(ToolInput("video", "text"), ToolInput("url", "text"),
                ToolInput("at", "number", false), ToolInput("gain", "number", false)),
            returns = "video"
        )
    )

    /** Finds sound effects and returns them as lines plus the raw list for the next step. */
    private suspend fun find(query: String): Pair<String, JSONArray> {
        val body = JSONObject().apply {
            put("query", query)
            put("kind", "sfx")
        }
        val answer = NoraApi.post("/media/find", body)
        val files = answer.optJSONArray("files") ?: answer.optJSONArray("results") ?: JSONArray()
        if (files.length() == 0) {
            val error = answer.optString("error")
            return (if (error.isBlank()) "مفيش مؤثرات بالاسم ده في المكتبة." else "البحث ما رجعش: $error") to files
        }
        val lines = ArrayList<String>()
        for (i in 0 until minOf(files.length(), 8)) {
            val file = files.optJSONObject(i) ?: continue
            lines.add(
                "• " + file.optString("title", file.optString("name")) +
                    (if (file.has("seconds")) " (" + file.optDouble("seconds") + " ثانية)" else "") +
                    "\n  " + file.optString("url", file.optString("preview"))
            )
        }
        return ("لقيت " + files.length() + " مؤثر:\n" + lines.joinToString("\n")) to files
    }

    /** Plays a sound once so he can hear it. */
    private fun preview(url: String): String {
        if (url.isBlank()) return "محتاج لينك المؤثر."
        val context = appContext ?: return "محتاج سياق التطبيق."
        stopPreview()
        return runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { stopPreview() }
                setOnErrorListener { _, _, _ -> stopPreview(); true }
                prepareAsync()
            }
            "بشغّل المؤثر دلوقتي — قولي رأيك."
        }.getOrElse { error ->
            "ما قدرتش أشغّل المؤثر: " + (error.message ?: "سبب غير معروف")
        }
    }

    private fun stopPreview() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
    }

    /**
     * Places a sound on a video: the scene spec gains an audio layer with its own start and gain,
     * and the whole thing goes down the same render path.
     */
    private suspend fun place(video: String, url: String, atSeconds: Double, gain: Double): BiText {
        if (url.isBlank()) return BiText("محتاج لينك المؤثر.", "I need the sound's link.")
        val scenes = JSONArray()
        scenes.put(
            JSONObject().apply {
                put("source", video.ifBlank { "previous" })
                put("audio_layers", JSONArray().put(JSONObject().apply {
                    put("url", url)
                    put("at_seconds", atSeconds.coerceAtLeast(0.0))
                    put("gain", gain.coerceIn(0.0, 2.0))
                }))
            }
        )
        val note = "المؤثر اتحط على الفيديو" +
            (if (video.isBlank()) "" else " ($video)") +
            " عند الثانية " + atSeconds + " بمستوى " + gain
        return MotionTools.dispatch(scenes, note)
    }

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        when (target) {
            "sfx_find" -> {
                val query = values["query"].orEmpty()
                if (query.isBlank()) BiText("محتاج وصف المؤثر.", "I need the sound described.")
                else {
                    val (line, _) = find(query)
                    BiText(line, line)
                }
            }
            "sfx_preview" -> {
                val line = preview(values["url"].orEmpty())
                BiText(line, line)
            }
            "sfx_place" -> place(
                values["video"].orEmpty(),
                values["url"].orEmpty(),
                values["at"]?.toDoubleOrNull() ?: 0.0,
                values["gain"]?.toDoubleOrNull() ?: 1.0
            )
            else -> BiText("أداة مؤثرات مش معروفة: $target", "Unknown sound tool: $target")
        }
    }
}
