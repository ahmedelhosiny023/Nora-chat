package com.manzouma.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File

/**
 * A video, boiled down to what the model can read: a few frames and the words.
 *
 * Sending the video itself means tens of megabytes over his connection and a key on the phone.
 * A contact sheet of evenly-spaced frames plus the transcript answers the questions he actually
 * asks — what's in this, summarise it, what did he say — in a few hundred kilobytes, through the
 * path the app already uses for pictures.
 *
 * Three cases have an answer that is not a guess: a long video is sampled across its whole
 * length (not just the opening), a silent one says so instead of pretending the transcript is
 * empty because something failed, and an unreadable one says it could not be read.
 */
object VideoBrief {

    /** How many frames a sheet carries, and how big each one is. */
    const val FRAMES = 6
    const val FRAME_SIDE = 480

    /** The longest transcript that travels with the frames. */
    const val TRANSCRIPT_LIMIT = 6_000

    /** Where each frame is taken from: evenly across the whole video, never the first frame only. */
    fun moments(durationMs: Long, count: Int = FRAMES): List<Long> {
        if (durationMs <= 0L || count <= 0) return emptyList()
        val step = durationMs / (count + 1)
        if (step <= 0L) return listOf(durationMs / 2)
        return (1..count).map { index -> step * index }
    }

    /** A transcript longer than the limit is cut, and the cut is marked rather than hidden. */
    fun trimTranscript(text: String, limit: Int = TRANSCRIPT_LIMIT): String {
        val clean = text.trim()
        if (clean.length <= limit) return clean
        return clean.take(limit).trimEnd() + "… [الباقي مقصوص]"
    }

    /** What he is told when there is nothing to send, or when the video carried no words. */
    fun note(frames: Int, transcript: String, durationMs: Long): BiText {
        val minutes = (durationMs / 60_000).toInt()
        val length = if (minutes >= 1) "$minutes د" else "${durationMs / 1000} ث"
        return when {
            frames == 0 -> BiText(
                "ما قدرت أقرأ الفيديو ده.",
                "I could not read this video."
            )
            transcript.isBlank() -> BiText(
                "الفيديو $length، وفي $frames لقطات، بس ما في كلام فيه.",
                "The video is $length, with $frames frames, and there are no words in it."
            )
            else -> BiText(
                "الفيديو $length، خدت $frames لقطات موزّعة عليه، ومعها الكلام.",
                "The video is $length; I took $frames frames across it, with the words."
            )
        }
    }

    /** The frames, evenly spread, each no bigger than [FRAME_SIDE] on its long side. */
    fun frames(context: Context, file: File, count: Int = FRAMES): List<Bitmap> {
        if (!file.isFile) return emptyList()
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.fromFile(file))
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            moments(duration, count).mapNotNull { atMs ->
                runCatching {
                    retriever.getFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }.getOrNull()
            }.map { small(it) }
        } catch (error: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** The frames as one picture, so the model gets them in a single attachment. */
    fun sheet(frames: List<Bitmap>, columns: Int = 3): Bitmap? {
        if (frames.isEmpty()) return null
        val cols = columns.coerceAtLeast(1)
        val rows = (frames.size + cols - 1) / cols
        val cell = frames.maxOf { maxOf(it.width, it.height) }
        val sheet = Bitmap.createBitmap(cols * cell, rows * cell, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.BLACK)
        frames.forEachIndexed { index, frame ->
            val x = (index % cols) * cell + (cell - frame.width) / 2
            val y = (index / cols) * cell + (cell - frame.height) / 2
            canvas.drawBitmap(frame, x.toFloat(), y.toFloat(), null)
        }
        return sheet
    }

    /** A contact sheet as a JPEG file, or null when there was nothing to draw. */
    fun sheetFile(context: Context, video: File, dest: File, count: Int = FRAMES): File? {
        val frames = frames(context, video, count)
        val sheet = sheet(frames) ?: return null
        dest.parentFile?.mkdirs()
        return runCatching {
            dest.outputStream().use { out ->
                sheet.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            sheet.recycle()
            frames.forEach { it.recycle() }
            dest.takeIf { it.length() > 0L }
        }.getOrNull()
    }

    private fun small(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= FRAME_SIDE) return bitmap
        val scale = FRAME_SIDE.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )
    }
}
