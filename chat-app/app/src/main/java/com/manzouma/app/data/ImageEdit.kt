package com.manzouma.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.manzouma.app.net.NoraApi
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * A change to a picture, made on the worker: the same picture comes back with one thing
 * changed. The composition, the objects and the light stay; a small logo or a face can shift a
 * little, and the app says so instead of promising the picture is untouched.
 *
 * The model refuses anything 512 pixels or wider, so the picture is shrunk on the phone first
 * — which also makes the upload small — and the answer is written back as a JPEG in the chat's
 * own folder.
 */
object ImageEdit {

    /** Under the model's own limit, with room to spare. */
    const val MAX_SIDE = 480

    data class Done(val file: File, val model: String, val ms: Long)

    /** What goes up: the picture, shrunk, and the words he said. */
    fun prepare(source: File): String? {
        val bitmap = BitmapFactory.decodeFile(source.absolutePath) ?: return null
        val longest = maxOf(bitmap.width, bitmap.height)
        val scaled = if (longest <= MAX_SIDE) {
            bitmap
        } else {
            val ratio = MAX_SIDE.toFloat() / longest
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        }
        val bytes = ByteArrayOutputStream().use { stream ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, stream)
            stream.toByteArray()
        }
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /** Sends one edit and writes the answer where the chat keeps its files. */
    suspend fun edit(source: File, instruction: String, dest: File): Done {
        val encoded = prepare(source) ?: throw IllegalArgumentException("unreadable picture")
        val answer = NoraApi.post(
            "/edit",
            JSONObject().apply {
                put("image_base64", encoded)
                put("mime", "image/jpeg")
                put("instruction", instruction)
            }
        )
        val returned = answer.optString("image_base64")
        if (returned.isBlank()) throw IllegalStateException("no picture came back")
        dest.parentFile?.mkdirs()
        val bytes = Base64.decode(returned, Base64.DEFAULT)
        if (!AtomicFile.write(dest) { bytes } || ImageOps.sizeOf(dest) == null) {
            // A picture that will not open is not a picture: it is a failure said plainly,
            // not a broken frame in his thread.
            throw IllegalStateException("the picture that came back will not open")
        }
        return Done(file = dest, model = answer.optString("model"), ms = answer.optLong("ms", 0L))
    }
}

/** What he says when he wants a picture changed. */
object ImageAsks {

    private val CHANGE_CUES = listOf(
        "غيّر", "غير", "بدّل", "بدل", "عدّل", "عدل", "حوّل", "حول", "change", "make"
    )
    private val EDIT_TARGETS = listOf(
        "لون", "الكوباية", "الكوب", "القبعة", "الخلفية", "الشعر", "القميص", "التيشيرت",
        "الجام", "الجزمة", "الشنطة", "colour", "color", "hat", "cup", "shirt", "background"
    )

    /** True when the sentence asks for a change to a picture. */
    fun asksForEdit(text: String): Boolean {
        val lowered = text.lowercase()
        return CHANGE_CUES.any { lowered.contains(it) } && EDIT_TARGETS.any { lowered.contains(it) }
    }
}
