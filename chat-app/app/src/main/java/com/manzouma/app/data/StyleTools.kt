package com.manzouma.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import com.manzouma.app.net.MediaApi
import com.manzouma.app.net.NoraApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale

/**
 * A video's style, learned from the video itself.
 *
 * He sends a video he likes. The phone measures what can be measured on the phone — how long the
 * video is, how the shots are cut and how fast, the colours and the grade, the frame and its
 * aspect, how it opens and closes — and reads the on-screen text through the worker's reader.
 * The sound is transcribed to tell speech from music. What comes out is a recipe written in his
 * words, saved next to his other settings, so it can be read, edited and reused later.
 *
 * Nothing is invented. A piece that cannot be measured (no audio track, no readable text, the
 * sound could not be transcribed) is named as missing in the recipe and in the answer, and it is
 * never filled with a guess.
 */
object StyleTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "style_learn", "اتعلّم ستايل فيديو",
            "بياخد فيديو وبيطلع ستايل مكتوب: طول اللقطات وإيقاع القطع، النص على الشاشة ووقته، " +
                "الألوان والجراد، الصوت والكلام، الإطار، وطريقة الفتح والقفل",
            ToolKind.PHONE, "style_learn",
            listOf(ToolInput("video", "text"), ToolInput("name", "text", false)), returns = "text"
        ),
        ToolSpec(
            "style_list", "الستايلات المحفوظة",
            "بيسرد الستايلات اللي اتعلمها ومحفوظة على التلفون، بتاريخها وأرقامها",
            ToolKind.PHONE, "style_list", emptyList(), returns = "text"
        ),
        ToolSpec(
            "style_make", "فيديو بستايل محفوظ",
            "بيعمل فيديو جديد عن موضوع تختاره بنفس الستايل: نفس إيقاع القطع وطول اللقطات والنص",
            ToolKind.PHONE, "style_make",
            listOf(ToolInput("style", "text"), ToolInput("topic", "text"),
                ToolInput("seconds", "number", false)), returns = "video"
        ),
        ToolSpec(
            "style_read", "اقرا أي ملف أو لينك",
            "بيقرا صورة أو صوت أو فيديو أو لينك (ريلز، يوتيوب) وبيقول اللي فيه: النص اللي على الشاشة، " +
                "الألوان، الكلام والسرعة، والمدة",
            ToolKind.PHONE, "style_read",
            listOf(ToolInput("source", "text")), returns = "text"
        ),
        ToolSpec(
            "style_edit", "عدّل ستايل محفوظ",
            "بيغيّر خانة في الستايل: طول اللقطة، موضع النص، اللون، الاسم، أو ملاحظة",
            ToolKind.PHONE, "style_edit",
            listOf(ToolInput("style", "text"), ToolInput("field", "text"), ToolInput("value", "text")),
            returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = runBlocking {
        when (target) {
            "style_learn" -> learn(values["video"].orEmpty(), values["name"])
            "style_list" -> list()
            "style_read" -> read(values["source"].orEmpty())
            "style_make" -> make(
                values["style"].orEmpty(),
                values["topic"].orEmpty(),
                values["seconds"]?.toIntOrNull()
            )
            "style_edit" -> edit(
                values["style"].orEmpty(),
                values["field"].orEmpty(),
                values["value"].orEmpty()
            )
            else -> BiText("أداة ستايل مش معروفة: $target", "Unknown style tool: $target")
        }
    }

    // ---------------------------------------------------------------- where the recipes live

    private fun dir(context: Context): File {
        val base = File(context.filesDir, "nora")
        if (!base.exists()) base.mkdirs()
        val styles = File(base, "styles")
        if (!styles.exists()) styles.mkdirs()
        return styles
    }

    private fun indexFile(context: Context) = File(dir(context), "index.json")

    private fun loadIndex(context: Context): JSONArray = runCatching {
        val file = indexFile(context)
        if (file.exists()) JSONArray(file.readText()) else JSONArray()
    }.getOrDefault(JSONArray())

    private fun saveIndex(context: Context, index: JSONArray) {
        AtomicFile.write(indexFile(context)) { index.toString().toByteArray() }
    }

    private fun slugOf(name: String): String {
        val cleaned = name.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), "-")
            .trim('-')
        return if (cleaned.isBlank()) "style-" + System.currentTimeMillis() else cleaned.take(48)
    }

    private fun when_(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))

    private fun loadRecipe(context: Context, wanted: String): JSONObject? {
        val index = loadIndex(context)
        if (index.length() == 0) return null
        val ask = wanted.trim().lowercase(Locale.ROOT)
        var pick: JSONObject? = null
        if (ask.isBlank() || ask == "last" || ask == "latest" || ask == "آخر" || ask == "الاخير" || ask == "الأخير") {
            var newest = -1L
            for (i in 0 until index.length()) {
                val entry = index.optJSONObject(i) ?: continue
                if (entry.optLong("learned_at") > newest) {
                    newest = entry.optLong("learned_at")
                    pick = entry
                }
            }
        } else {
            for (i in 0 until index.length()) {
                val entry = index.optJSONObject(i) ?: continue
                val name = entry.optString("name").lowercase(Locale.ROOT)
                val slug = entry.optString("slug").lowercase(Locale.ROOT)
                if (name == ask || slug == ask || name.contains(ask) || ask.contains(name)) pick = entry
            }
        }
        val found = pick ?: return null
        val file = File(dir(context), found.optString("slug") + ".json")
        return runCatching { if (file.exists()) JSONObject(file.readText()) else null }.getOrNull()
    }

    // ------------------------------------------------------------------------- the analysis

    /** One sampled moment: when it is, how bright, and its average colour. */
    private data class Sample(val atMs: Long, val luma: Double, val r: Int, val g: Int, val b: Int)

    private fun sampleOf(atMs: Long, bitmap: Bitmap): Sample {
        val small = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
        var rs = 0L
        var gs = 0L
        var bs = 0L
        for (y in 0 until small.height) {
            for (x in 0 until small.width) {
                val pixel = small.getPixel(x, y)
                rs += (pixel shr 16) and 0xFF
                gs += (pixel shr 8) and 0xFF
                bs += pixel and 0xFF
            }
        }
        val count = (small.width * small.height).coerceAtLeast(1)
        if (small !== bitmap) small.recycle()
        val r = (rs / count).toInt()
        val g = (gs / count).toInt()
        val b = (bs / count).toInt()
        val luma = 0.299 * r + 0.587 * g + 0.114 * b
        return Sample(atMs, luma, r, g, b)
    }

    private fun jpeg(bitmap: Bitmap, width: Int = 720): ByteArray? = runCatching {
        val scaled = if (bitmap.width > width) {
            val h = (bitmap.height.toLong() * width / bitmap.width).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, width, h, true)
        } else bitmap
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (scaled !== bitmap) scaled.recycle()
        out.toByteArray()
    }.getOrNull()

    /** Reads the text in one frame through the worker's reader. Null means it could not read. */
    private suspend fun readText(bitmap: Bitmap): String? {
        val bytes = jpeg(bitmap) ?: return null
        val body = JSONObject().apply {
            put("base64", Base64.getEncoder().encodeToString(bytes))
            put("mime", "image/jpeg")
            put("lang", "ar")
        }
        val answer = runCatching { NoraApi.post("/read-image", body) }.getOrNull() ?: return null
        if (!answer.optBoolean("ok", false)) return null
        val text = answer.optString("text").trim()
        return text.ifBlank { "" }
    }

    private fun words(text: String): Int =
        if (text.isBlank()) 0 else text.split(Regex("\\s+")).count { it.isNotBlank() }

    /** What the sound is: speech or not, and how fast it runs. Null means it could not be heard. */
    private suspend fun speech(file: File, mime: String = "video/mp4"): String? {
        val body = if (file.length() <= 8L * 1024 * 1024) {
            JSONObject().apply {
                put("media_base64", Base64.getEncoder().encodeToString(file.readBytes()))
                put("mime", mime)
                put("name", file.name)
            }
        } else {
            val blob = runCatching { MediaApi.upload(file, mime) }.getOrNull() ?: return null
            val started = runCatching {
                MediaApi.start("video_extract_audio", JSONObject(), listOf(blob))
            }.getOrNull() ?: return null
            var job = started
            var waited = 0
            while (!job.finished && waited < 150) {
                delay(3000)
                waited += 3
                job = runCatching { MediaApi.status(job.id) }.getOrNull() ?: return null
            }
            val output = job.outputs.firstOrNull() ?: return null
            val dest = File(file.parentFile ?: file, "style-audio-" + System.currentTimeMillis() + ".m4a")
            runCatching { MediaApi.download(output.blobId, dest) }.getOrNull() ?: return null
            val bytes = runCatching { dest.readBytes() }.getOrNull() ?: return null
            if (bytes.isEmpty()) return null
            JSONObject().apply {
                put("media_base64", Base64.getEncoder().encodeToString(bytes))
                put("mime", output.mime.ifBlank { "audio/mp4" })
                put("name", output.name.ifBlank { "audio.m4a" })
            }
        }
        val answer = runCatching { NoraApi.post("/transcribe", body) }.getOrNull() ?: return null
        val text = answer.optString("text").trim()
        if (text.isNotBlank()) return text
        val segments = answer.optJSONArray("segments") ?: return ""
        val builder = StringBuilder()
        for (i in 0 until segments.length()) {
            val segment = segments.optJSONObject(i) ?: continue
            builder.append(segment.optString("text")).append(' ')
        }
        return builder.toString().trim()
    }

    // --------------------------------------------------------------------------- the recipe

    private suspend fun learn(video: String, name: String?): BiText {
        val context = appContext ?: return BiText(
            "محتاج التطبيق شغّال عشان أقرا الفيديو.",
            "The app has to be running to read the video."
        )
        val (resolved, why) = resolve(context, video)
        if (resolved == null) return BiText(why, why)
        val file = resolved
        if (kindOf(file) != "video") {
            val text = readAny(file)
            return BiText(text, text)
        }

        val retriever = MediaMetadataRetriever()
        val samples = ArrayList<Sample>()
        var durationMs = 0L
        var width = 0
        var height = 0
        var rotation = 0
        var fps = 0.0
        var hasAudio = false
        var audioBitrate = 0
        try {
            retriever.setDataSource(file.absolutePath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            fps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toDoubleOrNull() ?: 0.0
            hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            audioBitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
        } catch (e: Exception) {
            runCatching { retriever.release() }
            return BiText(
                "مقدرتش أفتح الفيديو ده كفيديو. لو الملف مش فيديو، ابعتهولي بصيغة mp4 أو mov.",
                "I could not open that file as a video. If it is not one, send it as mp4 or mov."
            )
        }

        if (durationMs <= 0L) {
            runCatching { retriever.release() }
            return BiText(
                "الفيديو من غير مدة معروفة، فمفيش حاجة أقدر أقيسها.",
                "The video has no readable duration, so there is nothing I can measure."
            )
        }

        // Frames across the whole video: the cut rhythm and the colours come from these.
        val wanted = 48
        val stepMs = (durationMs / wanted).coerceAtLeast(150L)
        var at = 0L
        try {
            while (at < durationMs) {
                val frame = retriever.getFrameAtTime(at * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                if (frame != null) {
                    samples.add(sampleOf(at, frame))
                    frame.recycle()
                }
                at += stepMs
            }
        } catch (e: Exception) {
            // A frame that will not decode is skipped; the rest still measure.
        }

        // The text on screen: read at four moments, and the place it sits from the middle frame.
        val textSamples = JSONArray()
        var textAnalysed = false
        var textMissing = ""
        var textPosition = ""
        var textFound = false
        val moments = longArrayOf(
            (durationMs * 10 / 100), (durationMs * 40 / 100),
            (durationMs * 65 / 100), (durationMs * 90 / 100)
        )
        for ((order, moment) in moments.withIndex()) {
            val frame = runCatching {
                retriever.getFrameAtTime(moment * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
            }.getOrNull() ?: continue
            val text = readText(frame)
            if (order == 1 && frame.height > 8) {
                val half = frame.height / 2
                val top = runCatching { Bitmap.createBitmap(frame, 0, 0, frame.width, half) }.getOrNull()
                val bottom = runCatching {
                    Bitmap.createBitmap(frame, 0, half, frame.width, frame.height - half)
                }.getOrNull()
                val topText = top?.let { readText(it) }
                val bottomText = bottom?.let { readText(it) }
                if (top != null) top.recycle()
                if (bottom != null) bottom.recycle()
                textPosition = when {
                    !topText.isNullOrBlank() && bottomText.isNullOrBlank() -> "فوق"
                    topText.isNullOrBlank() && !bottomText.isNullOrBlank() -> "تحت"
                    !topText.isNullOrBlank() && !bottomText.isNullOrBlank() -> "فوق وتحت"
                    else -> ""
                }
            }
            frame.recycle()
            if (text == null) continue
            textAnalysed = true
            if (text.isNotBlank()) {
                textFound = true
                textSamples.put(JSONObject().apply {
                    put("at_ms", moment)
                    put("text", text.take(300))
                })
            }
        }
        if (!textAnalysed) {
            textMissing = "مقدرتش أقرا النص اللي على الشاشة — قارئ الصور مردّش."
        }

        // The sound.
        val audio = JSONObject()
        audio.put("has_audio", hasAudio)
        if (!hasAudio) {
            audio.put("analysed", false)
            audio.put("missing", "مفيش مسار صوت في الفيديو، فمفيش موسيقى ولا كلام يتقاس.")
        } else {
            val spoken = speech(file)
            if (spoken == null) {
                audio.put("analysed", false)
                audio.put("missing", "الصوت موجود بس التفريغ فشل، فمش هخمّن إذا كان كلام ولا موسيقى.")
            } else {
                val count = words(spoken)
                val audioSeconds = (durationMs / 1000.0).coerceAtLeast(0.1)
                audio.put("analysed", true)
                audio.put("speech", count > 0)
                audio.put("words", count)
                audio.put("words_per_second", Math.round(count / audioSeconds * 100.0) / 100.0)
                audio.put("first_words", spoken.take(160))
                audio.put("bitrate", audioBitrate)
            }
        }

        runCatching { retriever.release() }

        // The cuts: a jump in brightness or colour between two sampled frames is a cut.
        val cuts = ArrayList<Long>()
        for (i in 1 until samples.size) {
            val previous = samples[i - 1]
            val current = samples[i]
            val lumaJump = Math.abs(current.luma - previous.luma)
            val colourJump = (
                Math.abs(current.r - previous.r) +
                    Math.abs(current.g - previous.g) +
                    Math.abs(current.b - previous.b)
                ) / 3.0
            if (lumaJump * 0.6 + colourJump * 0.4 > 26.0) cuts.add(current.atMs)
        }
        val lengths = ArrayList<Long>()
        var last = 0L
        for (cut in cuts) {
            if (cut - last > 200) {
                lengths.add(cut - last)
                last = cut
            }
        }
        if (durationMs - last > 200) lengths.add(durationMs - last)
        val meanShot = if (lengths.isEmpty()) durationMs else lengths.sum() / lengths.size
        val seconds = (durationMs / 1000.0).coerceAtLeast(0.1)

        // The colours.
        var lumaSum = 0.0
        var rSum = 0.0
        var gSum = 0.0
        var bSum = 0.0
        var saturationSum = 0.0
        for (sample in samples) {
            lumaSum += sample.luma
            rSum += sample.r
            gSum += sample.g
            bSum += sample.b
            val high = Math.max(sample.r, Math.max(sample.g, sample.b)).toDouble()
            val low = Math.min(sample.r, Math.min(sample.g, sample.b)).toDouble()
            saturationSum += if (high <= 0.0) 0.0 else (high - low) / high * 100.0
        }
        val n = samples.size.coerceAtLeast(1)
        val meanLuma = lumaSum / n
        var variance = 0.0
        for (sample in samples) variance += (sample.luma - meanLuma) * (sample.luma - meanLuma)
        val contrast = Math.sqrt(variance / n)
        val meanR = (rSum / n).toInt().coerceIn(0, 255)
        val meanG = (gSum / n).toInt().coerceIn(0, 255)
        val meanB = (bSum / n).toInt().coerceIn(0, 255)
        val saturation = saturationSum / n
        val hex = String.format(Locale.US, "#%02X%02X%02X", meanR, meanG, meanB)
        val temperature = when {
            meanR - meanB > 18 -> "دافي (أحمر/برتقالي أكتر)"
            meanB - meanR > 18 -> "بارد (أزرق/أخضر أكتر)"
            else -> "متوازن"
        }
        val brightness = when {
            meanLuma < 70 -> "غامق"
            meanLuma > 170 -> "فاتح"
            else -> "متوسط"
        }

        val orientation = when {
            width <= 0 || height <= 0 -> "مش معروف"
            height > width -> "طولي"
            width > height -> "عرضي"
            else -> "مربع"
        }
        val ratio = if (width > 0 && height > 0) {
            val divisor = gcd(width, height)
            (width / divisor).toString() + ":" + (height / divisor)
        } else "مش معروف"

        val opening = if (lengths.isNotEmpty()) lengths.first() else durationMs
        val closing = if (lengths.isNotEmpty()) lengths.last() else durationMs

        val recipeName = name?.takeIf { it.isNotBlank() } ?: ("ستايل " + when_(System.currentTimeMillis()))
        val recipe = JSONObject().apply {
            put("name", recipeName)
            put("slug", slugOf(recipeName))
            put("source", file.name)
            put("learned_at", System.currentTimeMillis())
            put("duration_ms", durationMs)
            put("frame", JSONObject().apply {
                put("width", width)
                put("height", height)
                put("rotation", rotation)
                put("fps", fps)
                put("orientation", orientation)
                put("ratio", ratio)
            })
            put("cuts", JSONObject().apply {
                put("count", cuts.size)
                put("per_10_seconds", Math.round(cuts.size / seconds * 10.0 * 100.0) / 100.0)
                put("mean_shot_ms", meanShot)
                put("fastest_ms", lengths.minOrNull() ?: durationMs)
                put("slowest_ms", lengths.maxOrNull() ?: durationMs)
                put("lengths_ms", JSONArray(lengths))
            })
            put("text", JSONObject().apply {
                put("analysed", textAnalysed)
                put("found", textFound)
                put("position", textPosition)
                put("samples", textSamples)
                put("typeface", "مش مقاس — قارئ الصور بيقرا الكلام مش الخط")
                if (textMissing.isNotBlank()) put("missing", textMissing)
            })
            put("colour", JSONObject().apply {
                put("mean_hex", hex)
                put("brightness", Math.round(meanLuma))
                put("brightness_word", brightness)
                put("saturation", Math.round(saturation))
                put("contrast", Math.round(contrast))
                put("temperature", temperature)
                put("sampled_frames", samples.size)
            })
            put("audio", audio)
            put("opening", JSONObject().apply {
                put("first_shot_ms", opening)
                put("starts_on", if (textFound) "نص على الشاشة" else "صورة أو مشهد")
            })
            put("closing", JSONObject().apply {
                put("last_shot_ms", closing)
            })
        }

        val stored = File(dir(context), recipe.optString("slug") + ".json")
        AtomicFile.write(stored) { recipe.toString().toByteArray() }
        val index = loadIndex(context)
        var replaced = false
        for (i in 0 until index.length()) {
            val entry = index.optJSONObject(i) ?: continue
            if (entry.optString("slug") == recipe.optString("slug")) {
                index.put(i, summaryOf(recipe))
                replaced = true
            }
        }
        if (!replaced) index.put(summaryOf(recipe))
        saveIndex(context, index)

        val lines = ArrayList<String>()
        lines.add("اتعلمت الستايل «" + recipeName + "» من " + file.name + ".")
        lines.add("المدة: " + Math.round(seconds) + " ثانية، " + orientation + " " + ratio +
            (if (width > 0) " (" + width + "×" + height + ")" else "") +
            (if (fps > 0) " بـ" + Math.round(fps) + " إطار/ثانية" else ""))
        lines.add("القطع: " + cuts.size + " قطعة، يعني " +
            (Math.round(cuts.size / seconds * 10.0 * 100.0) / 100.0) + " كل 10 ثواني، ومتوسط اللقطة " +
            Math.round(meanShot / 100.0) / 10.0 + " ثانية")
        lines.add("الفتح: أول لقطة " + Math.round(opening / 100.0) / 10.0 +
            " ثانية، والقفل: آخر لقطة " + Math.round(closing / 100.0) / 10.0 + " ثانية")
        lines.add("الألوان: " + hex + "، " + brightness + "، " + temperature +
            "، تشبّع " + Math.round(saturation) + "%")
        if (textAnalysed && textFound) {
            val first = textSamples.optJSONObject(0)?.optString("text").orEmpty()
            lines.add("النص على الشاشة: موجود" +
                (if (textPosition.isNotBlank()) " وموضعه " + textPosition else "") +
                ". أول اللي اتقرا: «" + first.take(80) + "»")
        } else if (textAnalysed) {
            lines.add("النص على الشاشة: مفيش نص اتقرا في اللقطات اللي فحصتها.")
        } else {
            lines.add("النص على الشاشة: " + textMissing)
        }
        if (!hasAudio) {
            lines.add("الصوت: " + audio.optString("missing"))
        } else if (audio.optBoolean("analysed")) {
            if (audio.optBoolean("speech")) {
                lines.add("الصوت: كلام — " + audio.optInt("words") + " كلمة، بمعدل " +
                    audio.optDouble("words_per_second") + " كلمة/ثانية. أوله: «" +
                    audio.optString("first_words").take(80) + "»")
            } else {
                lines.add("الصوت: مفيش كلام مفهوم — يبقى موسيقى أو مؤثرات.")
            }
        } else {
            lines.add("الصوت: " + audio.optString("missing"))
        }
        lines.add("الستايل محفوظ على التلفون باسم «" + recipeName + "». تقدر تعدّله أو تطلب «فيديو بستايل " +
            recipeName + "».")
        return BiText(lines.joinToString("\n"), lines.joinToString("\n"))
    }

    private fun summaryOf(recipe: JSONObject): JSONObject = JSONObject().apply {
        put("name", recipe.optString("name"))
        put("slug", recipe.optString("slug"))
        put("learned_at", recipe.optLong("learned_at"))
        put("source", recipe.optString("source"))
        put("mean_shot_ms", recipe.optJSONObject("cuts")?.optLong("mean_shot_ms") ?: 0L)
        put("duration_ms", recipe.optLong("duration_ms"))
        put("text_found", recipe.optJSONObject("text")?.optBoolean("found") ?: false)
        put("speech", recipe.optJSONObject("audio")?.optBoolean("speech") ?: false)
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a.coerceAtLeast(1) else gcd(b, a % b)

    /**
     * The file behind what he gave: a path on the phone, a link, or a file the worker already
     * holds. A link is downloaded by the worker's own grab path, and every failure comes back as
     * the reason in words — the caller repeats it and asks for the file instead of guessing.
     */
    private suspend fun resolve(context: Context, reference: String): Pair<File?, String> {
        val wanted = reference.trim()
        if (wanted.isBlank()) return null to "مفيش ملف ولا لينك."
        if (wanted.startsWith("http://") || wanted.startsWith("https://")) return fromLink(context, wanted)
        val direct = File(wanted)
        if (direct.isFile) return direct to ""
        val cache = File(context.cacheDir, "style")
        if (!cache.exists()) cache.mkdirs()
        val dest = File(cache, "blob-" + System.currentTimeMillis() + ".mp4")
        val fetched = runCatching { MediaApi.download(wanted, dest) }.getOrNull()
        if (fetched != null && fetched.isFile && fetched.length() > 0L) return fetched to ""
        return null to ("مش لاقي «" + wanted + "» على التلفون ومش لينك ينزّل. ابعتّه في الشات أو ابعت اللينك.")
    }

    /** A link: the worker opens the page, reads its licence, and hands the file over. */
    private suspend fun fromLink(context: Context, link: String): Pair<File?, String> {
        val body = JSONObject().apply { put("page_url", link) }
        val answer = runCatching { NoraApi.post("/media/grab", body) }.getOrNull()
            ?: return null to ("اللينك " + link + " مقدرتش أوصله — الشبكة مردّتش.")
        if (!answer.optBoolean("ok", false)) {
            val why = when {
                answer.optString("state") == "needs_his_decision" ->
                    answer.optString("ask_ar").ifBlank { "الصفحة " + link + " محتاجة قرارك قبل التنزيل." }
                answer.optString("error").isNotBlank() -> answer.optString("error")
                else -> answer.optString("reason").ifBlank { "مفيش ملف ينزّل من الصفحة." }
            }
            return null to (why + " ابعتلي الملف نفسه من التلفون وأنا أقراه زي ما هو.")
        }
        val fileInfo = answer.optJSONObject("file")
        val path = answer.optString("download").ifBlank {
            "/media/file/" + (fileInfo?.optString("id").orEmpty())
        }
        if (path == "/media/file/") {
            return null to ("الصفحة فتحت بس مفيش ملف اتحدد فيها (" + link + "). ابعتلي الملف نفسه.")
        }
        val mime = fileInfo?.optString("mime").orEmpty()
        val cache = File(context.cacheDir, "style")
        if (!cache.exists()) cache.mkdirs()
        val dest = File(cache, "link-" + System.currentTimeMillis() + "." + extensionFor(mime, link))
        runCatching { NoraApi.getToFile(path, dest) }
        if (!dest.isFile || dest.length() == 0L) {
            return null to ("الصفحة فتحت بس تنزيل الملف فشل (" + link + "). ابعتلي الملف نفسه.")
        }
        return dest to ""
    }

    private fun extensionFor(mime: String, url: String): String {
        val m = mime.lowercase(Locale.ROOT)
        return when {
            m.contains("video/mp4") -> "mp4"
            m.contains("video/quicktime") -> "mov"
            m.contains("video/webm") -> "webm"
            m.contains("image/jpeg") -> "jpg"
            m.contains("image/png") -> "png"
            m.contains("image/webp") -> "webp"
            m.contains("audio/mpeg") -> "mp3"
            m.contains("audio/mp4") || m.contains("audio/aac") -> "m4a"
            m.contains("audio/wav") -> "wav"
            m.contains("audio/ogg") -> "ogg"
            else -> {
                val guess = url.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (guess.length in 2..5 && guess.all { it.isLetterOrDigit() }) guess else "bin"
            }
        }
    }

    private fun kindOf(file: File): String {
        val ext = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when {
            ext in listOf("mp4", "mov", "m4v", "webm", "mkv", "3gp", "avi") -> "video"
            ext in listOf("jpg", "jpeg", "png", "webp", "heic", "bmp", "gif") -> "image"
            ext in listOf("mp3", "m4a", "aac", "wav", "ogg", "opus", "flac", "amr") -> "audio"
            else -> "unknown"
        }
    }

    private fun audioMime(file: File): String = when (file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        else -> "audio/mp4"
    }

    // ------------------------------------------------------- reading an image or an audio file

    private suspend fun readAny(file: File): String = when (kindOf(file)) {
        "image" -> readImageFile(file)
        "audio" -> readAudioFile(file)
        else -> "الملف " + file.name + " مش فيديو ولا صورة ولا صوت، فمفيش حاجة أقدر أقراها فيه."
    }

    private suspend fun readImageFile(file: File): String {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            ?: return "الملف " + file.name + " مش صورة أقدر أفتحها."
        val lines = ArrayList<String>()
        try {
            lines.add("الصورة: " + file.name + "، " + bitmap.width + "×" + bitmap.height)
            val sample = sampleOf(0, bitmap)
            val hex = String.format(Locale.US, "#%02X%02X%02X", sample.r, sample.g, sample.b)
            val high = Math.max(sample.r, Math.max(sample.g, sample.b)).toDouble()
            val low = Math.min(sample.r, Math.min(sample.g, sample.b)).toDouble()
            val saturation: Double = if (high <= 0.0) 0.0 else ((high - low) / high * 100.0)
            lines.add("الألوان: " + hex + "، " +
                (if (sample.luma < 70) "غامقة" else if (sample.luma > 170) "فاتحة" else "متوسطة") +
                "، تشبّع " + Math.round(saturation) + "%")
            val text = readText(bitmap)
            when {
                text == null -> lines.add("النص: مقدرتش أقراه — قارئ الصور مردّش.")
                text.isBlank() -> lines.add("النص: مفيش نص في الصورة.")
                else -> lines.add("النص اللي فيها: «" + text.take(600) + "»")
            }
        } finally {
            runCatching { bitmap.recycle() }
        }
        return lines.joinToString("\n")
    }

    private suspend fun readAudioFile(file: File): String {
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        try {
            retriever.setDataSource(file.absolutePath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            return "الملف " + file.name + " مش صوت أقدر أفتحه."
        } finally {
            runCatching { retriever.release() }
        }
        val lines = ArrayList<String>()
        val seconds = (durationMs / 1000.0).coerceAtLeast(0.1)
        lines.add("الصوت: " + file.name + "، " + Math.round(seconds) + " ثانية")
        val spoken = speech(file, audioMime(file))
        if (spoken == null) {
            lines.add("التفريغ: فشل — مش هخمّن اللي اتقال.")
        } else if (spoken.isBlank()) {
            lines.add("التفريغ: مفيش كلام مفهوم — يبقى موسيقى أو مؤثرات.")
        } else {
            val count = words(spoken)
            lines.add("التفريغ: " + count + " كلمة، بمعدل " +
                (Math.round(count / seconds * 100.0) / 100.0) + " كلمة/ثانية.")
            lines.add("الكلام: «" + spoken.take(900) + "»")
        }
        return lines.joinToString("\n")
    }

    private suspend fun read(source: String): BiText {
        val context = appContext ?: return BiText(
            "محتاج التطبيق شغّال عشان أقرا الملف.",
            "The app has to be running to read the file."
        )
        val (file, why) = resolve(context, source)
        if (file == null) return BiText(why, why)
        if (kindOf(file) == "video") {
            return BiText(
                "ده فيديو — لو عايز ستايله محفوظ قول «اتعلم الستايل ده» وأنا أقيسه وأحفظه.",
                "That is a video — say \"learn this style\" and I will measure it and save it."
            )
        }
        val text = readAny(file)
        return BiText(text, text)
    }

    // ---------------------------------------------------------------------------- the list

    private fun list(): BiText {
        val context = appContext ?: return BiText(
            "محتاج التطبيق شغّال عشان أقرا الستايلات.",
            "The app has to be running to read the styles."
        )
        val index = loadIndex(context)
        if (index.length() == 0) {
            return BiText(
                "مفيش ستايل محفوظ لحد دلوقتي. ابعتلي فيديو وأقول «اتعلم الستايل ده».",
                "No style is saved yet. Send me a video and say \"learn this style\"."
            )
        }
        val lines = ArrayList<String>()
        lines.add("الستايلات المحفوظة على التلفون (" + index.length() + "):")
        for (i in 0 until index.length()) {
            val entry = index.optJSONObject(i) ?: continue
            val shot = entry.optLong("mean_shot_ms") / 1000.0
            lines.add("- «" + entry.optString("name") + "» — " + when_(entry.optLong("learned_at")) +
                "، متوسط اللقطة " + Math.round(shot * 10.0) / 10.0 + " ثانية" +
                (if (entry.optBoolean("text_found")) "، فيها نص على الشاشة" else "") +
                (if (entry.optBoolean("speech")) "، فيها كلام" else "") +
                " (من " + entry.optString("source") + ")")
        }
        lines.add("تقدر تقول «فيديو بستايل ...» أو «عدّل ستايل ...».")
        return BiText(lines.joinToString("\n"), lines.joinToString("\n"))
    }

    // -------------------------------------------------------------------------- the build

    private suspend fun make(style: String, topic: String, seconds: Int?): BiText {
        val context = appContext ?: return BiText(
            "محتاج التطبيق شغّال عشان أبني الفيديو.",
            "The app has to be running to build the video."
        )
        val recipe = loadRecipe(context, style) ?: return BiText(
            "مفيش ستايل محفوظ بالاسم «" + style + "». اطلب «الستايلات المحفوظة» وتشوف القايمة.",
            "No saved style called \"" + style + "\". Ask for the saved styles and you will see the list."
        )
        if (topic.isBlank()) return BiText(
            "عايز الفيديو عن إيه؟",
            "What should the video be about?"
        )
        val total = (seconds ?: 15).coerceIn(6, 60)
        val meanShot = (recipe.optJSONObject("cuts")?.optLong("mean_shot_ms") ?: 2000L)
            .coerceIn(800L, 6000L)
        val wanted = ((total * 1000L) / meanShot).toInt().coerceIn(2, 12)

        val phrases = topic.split(Regex("[،,.!؟\\n]+")).map { it.trim() }.filter { it.isNotBlank() }
        val lines = if (phrases.size >= wanted) phrases.take(wanted) else phrases
        if (lines.isEmpty()) return BiText("الموضوع مش واضح.", "The topic is not clear.")

        val per = (total * 1000L / lines.size).toInt().coerceAtLeast(500)
        val palette = recipe.optJSONObject("colour")?.optString("mean_hex").orEmpty()
        val place = recipe.optJSONObject("text")?.optString("position").orEmpty()
        val scenes = JSONArray()
        for (line in lines) {
            scenes.put(JSONObject().apply {
                put("text", line.take(300))
                put("duration", Math.max(1, Math.round(per / 1000.0).toInt()))
                if (palette.isNotBlank()) put("color", palette)
                if (place.isNotBlank()) put("text_position", place)
            })
        }
        val note = "فيديو " + total + " ثانية بستايل «" + recipe.optString("name") + "»: " +
            lines.size + " لقطة بمتوسط " + Math.round(per / 100.0) / 10.0 + " ثانية"
        return MotionTools.dispatch(scenes, note)
    }

    // --------------------------------------------------------------------------- the edit

    private fun edit(style: String, field: String, value: String): BiText {
        val context = appContext ?: return BiText(
            "محتاج التطبيق شغّال عشان أعدّل الستايل.",
            "The app has to be running to edit the style."
        )
        val recipe = loadRecipe(context, style) ?: return BiText(
            "مفيش ستايل محفوظ بالاسم «" + style + "».",
            "No saved style called \"" + style + "\"."
        )
        if (field.isBlank() || value.isBlank()) return BiText(
            "عايز أعدّل إيه وفيه إيه؟ الخانات: mean_shot_ms، position، color، name، note.",
            "Which field, and to what? The fields: mean_shot_ms, position, color, name, note."
        )
        val what = field.trim().lowercase(Locale.ROOT)
        when (what) {
            "mean_shot_ms", "shot", "اللقطة", "طول-اللقطة" -> {
                val ms = value.trim().toLongOrNull()
                    ?: return BiText("طول اللقطة لازم يكون رقم بالمللي ثانية.", "The shot length has to be a number in milliseconds.")
                recipe.optJSONObject("cuts")?.put("mean_shot_ms", ms.coerceIn(400L, 8000L))
            }
            "position", "الموضع", "موضع" -> recipe.optJSONObject("text")?.put("position", value.trim())
            "color", "colour", "اللون", "لون" -> recipe.optJSONObject("colour")?.put("mean_hex", value.trim())
            "name", "الاسم", "اسم" -> {
                recipe.put("name", value.trim())
                recipe.put("slug", slugOf(value.trim()))
            }
            "note", "ملاحظة" -> recipe.put("note", value.trim())
            else -> return BiText(
                "الخانة «" + field + "» مش موجودة. الخانات: mean_shot_ms، position، color، name، note.",
                "There is no field called \"" + field + "\". The fields: mean_shot_ms, position, color, name, note."
            )
        }
        val file = File(dir(context), recipe.optString("slug") + ".json")
        AtomicFile.write(file) { recipe.toString().toByteArray() }
        val index = loadIndex(context)
        for (i in 0 until index.length()) {
            val entry = index.optJSONObject(i) ?: continue
            if (entry.optString("slug") == style || entry.optString("name") == style) index.put(i, summaryOf(recipe))
        }
        var found = false
        for (i in 0 until index.length()) {
            if (index.optJSONObject(i)?.optString("slug") == recipe.optString("slug")) found = true
        }
        if (!found) index.put(summaryOf(recipe))
        saveIndex(context, index)
        return BiText(
            "اتعدّل «" + recipe.optString("name") + "»: " + field + " بقى " + value + ".",
            "Updated \"" + recipe.optString("name") + "\": " + field + " is now " + value + "."
        )
    }
}
