package com.manzouma.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * The Quran recitation video, built in the app.
 *
 * He names the source; the app assembles the pieces and sends them down the same render path
 * the motion item uses. What the app needs for each verse:
 *
 *  - the recitation audio, one file per verse or one file with the timings of each verse;
 *  - the verse text, with the time it starts and ends;
 *  - the image behind it, from the media library or from him;
 *  - the Arabic text drawn on the image in a readable style, which the renderer does from the
 *    scene's own text and font settings.
 *
 * Nothing here invents a verse or a timing. If a piece is missing it says which piece, because
 * a wrong ayah on a finished video is worse than no video.
 */
object QuranVideo {

    /** One verse: its text, its timing, and the image behind it. */
    data class Verse(val text: String, val startMs: Long, val endMs: Long, val image: String?)

    /**
     * Builds the scene list. Every verse becomes one scene whose length is exactly its own
     * timing, so the text lands on the recitation rather than near it.
     */
    fun scenes(verses: List<Verse>, fontFamily: String, fontSize: Int, position: String): JSONArray {
        val array = JSONArray()
        for (verse in verses) {
            val length = ((verse.endMs - verse.startMs) / 1000.0)
            if (verse.text.isBlank() || length <= 0.0) continue
            array.put(
                JSONObject().apply {
                    put("text", verse.text)
                    put("duration", length)
                    if (!verse.image.isNullOrBlank()) put("image", verse.image)
                    put("start_ms", verse.startMs)
                    put("end_ms", verse.endMs)
                    put("text_style", JSONObject().apply {
                        put("family", fontFamily)
                        put("size", fontSize)
                        put("position", position)
                        put("rtl", true)
                        put("align", "center")
                        put("shadow", true)
                    })
                }
            )
        }
        return array
    }

    /** Checks what is missing before anything is rendered. */
    fun missing(audio: String, verses: List<Verse>, images: Int): String? = when {
        audio.isBlank() -> "ناقص مصدر التلاوة: ملف الصوت أو رابط التلاوة."
        verses.isEmpty() -> "ناقص نص الآيات مع توقيت كل آية."
        verses.any { it.text.isBlank() } -> "في آية من غير نص — مش هرندر آية ناقصة."
        verses.any { it.endMs <= it.startMs } -> "في آية توقيتها مش سليم (النهاية قبل البداية)."
        images == 0 && verses.all { it.image.isNullOrBlank() } -> "ناقص صورة خلفية واحدة على الأقل."
        else -> null
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "quran_video", "فيديو تلاوة",
            "بيعمل فيديو عمودي: التلاوة والصورة والآيات مكتوبة بالعربي في وقتها",
            ToolKind.PHONE, "quran_video",
            listOf(
                ToolInput("audio", "text"),
                ToolInput("verses", "text"),
                ToolInput("image", "text", false),
                ToolInput("font", "text", false),
                ToolInput("size", "number", false)
            ),
            returns = "video"
        ),
        ToolSpec(
            "quran_status", "حالة فيديو التلاوة",
            "بيقول الفيديو وصل لفين برقم الشغل",
            ToolKind.PHONE, "quran_status",
            listOf(ToolInput("job", "text")), returns = "text"
        )
    )

    /**
     * Verses come in as lines of "start|end|text" in milliseconds, which is the shape the app
     * can build from a timing file without inventing anything.
     */
    fun parseVerses(raw: String, image: String?): List<Verse> {
        val out = ArrayList<Verse>()
        for (line in raw.split('\n')) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val parts = trimmed.split('|', limit = 3)
            if (parts.size < 3) continue
            val start = parts[0].trim().toLongOrNull() ?: continue
            val end = parts[1].trim().toLongOrNull() ?: continue
            val text = parts[2].trim()
            if (text.isEmpty()) continue
            out.add(Verse(text, start, end, image))
        }
        return out
    }

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        when (target) {
            "quran_video" -> {
                val audio = values["audio"].orEmpty()
                val image = values["image"].orEmpty()
                val verses = parseVerses(values["verses"].orEmpty(), image.ifBlank { null })
                val gap = missing(audio, verses, if (image.isBlank()) 0 else 1)
                if (gap != null) {
                    BiText(gap, gap)
                } else {
                    val font = values["font"].orEmpty().ifBlank { "Amiri" }
                    val size = values["size"]?.toIntOrNull() ?: 64
                    val scenes = scenes(verses, font, size, "center")
                    val note = "فيديو تلاوة: " + verses.size + " آية، التلاوة " + audio
                    MotionTools.dispatch(scenes, note)
                }
            }
            "quran_status" -> MotionTools.status(values["job"].orEmpty())
            else -> BiText("أداة تلاوة مش معروفة: $target", "Unknown recitation tool: $target")
        }
    }
}

/**
 * Image generation and the picture side of the media work, called from the app.
 *
 * The generation itself happens on the worker — the phone does not run an image model — but the
 * call is the app's, the prompt is his, and the answer is the picture or the reason it failed.
 */
object ImageTools {

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "image_generate", "صمّم صورة",
            "بيعمل صورة من وصف بالكلام، بمقاس تحدده",
            ToolKind.PHONE, "image_generate",
            listOf(ToolInput("prompt", "text"), ToolInput("size", "number", false)), returns = "image"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        when (target) {
            "image_generate" -> {
                val prompt = values["prompt"].orEmpty()
                if (prompt.isBlank()) {
                    BiText("محتاج وصف الصورة.", "I need the picture described.")
                } else {
                    val body = JSONObject().apply {
                        put("prompt", prompt.take(2000))
                        put("size", values["size"]?.toIntOrNull() ?: 1024)
                    }
                    runCatching {
                        val answer = com.manzouma.app.net.NoraApi.post("/image", body)
                        val error = answer.optString("error")
                        if (error.isNotBlank()) {
                            BiText("الصورة ما اتعملتش: $error", "The picture was not made: $error")
                        } else {
                            BiText(
                                "الصورة جاهزة — " + answer.optString("url", "في مكتبة الوسائط"),
                                "The picture is ready — " + answer.optString("url", "in the media library")
                            )
                        }
                    }.getOrElse { failure ->
                        BiText(
                            "الصورة ما اتعملتش: " + (failure.message ?: "سبب غير معروف"),
                            "The picture was not made: " + (failure.message ?: "unknown reason")
                        )
                    }
                }
            }
            else -> BiText("أداة صورة مش معروفة: $target", "Unknown picture tool: $target")
        }
    }
}
