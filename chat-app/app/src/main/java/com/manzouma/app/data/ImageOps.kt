package com.manzouma.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * The four image tools that never leave the phone: resize, crop, compress, convert.
 *
 * They are here rather than on the server for one reason: they cost nothing and they are
 * instant. A round trip through the runner would take a minute for work the phone does in
 * fifty milliseconds, and it would spend a free-tier minute for nothing.
 *
 * Pure functions, a file in and a file out, so they can be called from the chat, from a
 * test, or from a future screen without knowing anything about either. Nothing here keeps
 * the decoded bitmap alive after it returns.
 */
object ImageOps {

    /** The most a phone-side tool will open. Above this the file goes to the runner instead. */
    const val MAX_INPUT_BYTES: Long = 24L * 1024 * 1024

    /** The most pixels it will hold in memory at once: about 48 MB at four bytes a pixel. */
    private const val MAX_PIXELS = 24_000_000

    /** The longest side any tool will write. */
    const val MAX_SIDE = 8192

    /** One finished file, and the numbers the chat line needs. */
    data class Result(val file: File, val width: Int, val height: Int, val bytes: Long) {
        val kilobytes: Int get() = (bytes / 1024L).toInt()
    }

    /** Something he can be told in one line, never a stack trace. */
    class Failed(message: String) : Exception(message)

    fun resize(src: File, dst: File, width: Int, height: Int?, keepAspect: Boolean = true): Result {
        if (width <= 0) throw Failed("العرض لازم يكون أكبر من صفر")
        val bitmap = decode(src)
        try {
            val targetWidth = width.coerceAtMost(MAX_SIDE)
            val targetHeight = when {
                height == null || keepAspect ->
                    (bitmap.height.toDouble() * targetWidth / bitmap.width).roundToInt().coerceAtLeast(1)
                else -> height.coerceIn(1, MAX_SIDE)
            }
            if (targetWidth > MAX_SIDE || targetHeight > MAX_SIDE) {
                throw Failed("الأبعاد كبيرة كتير")
            }
            val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
            try {
                return write(scaled, dst, Bitmap.CompressFormat.JPEG, 92)
            } finally {
                if (scaled !== bitmap) scaled.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun crop(src: File, dst: File, x: Int, y: Int, width: Int, height: Int): Result {
        val bitmap = decode(src)
        try {
            val left = x.coerceIn(0, bitmap.width - 1)
            val top = y.coerceIn(0, bitmap.height - 1)
            val right = (left + width).coerceIn(left + 1, bitmap.width)
            val bottom = (top + height).coerceIn(top + 1, bitmap.height)
            val cut = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
            try {
                return write(cut, dst, Bitmap.CompressFormat.JPEG, 92)
            } finally {
                if (cut !== bitmap) cut.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Under [targetKb] when he named a size, at [quality] when he did not. A target is met by
     * lowering the quality first and only then by halving the picture, because a smaller
     * picture loses more than a lower quality does.
     */
    fun compress(src: File, dst: File, targetKb: Int?, quality: Int = 82): Result {
        val bitmap = decode(src)
        var current = bitmap
        try {
            if (targetKb == null || targetKb <= 0) {
                return write(current, dst, Bitmap.CompressFormat.JPEG, quality.coerceIn(1, 100))
            }
            val targetBytes = targetKb.toLong() * 1024L
            repeat(3) {
                val bytes = bestUnder(current, targetBytes)
                if (bytes != null) {
                    dst.parentFile?.mkdirs()
                    FileOutputStream(dst).use { it.write(bytes) }
                    return Result(dst, current.width, current.height, dst.length())
                }
                // Even the lowest quality is too big: halve the picture and try again.
                val smaller = Bitmap.createScaledBitmap(
                    current,
                    (current.width / 2).coerceAtLeast(1),
                    (current.height / 2).coerceAtLeast(1),
                    true
                )
                if (current !== bitmap) current.recycle()
                current = smaller
            }
            return write(current, dst, Bitmap.CompressFormat.JPEG, 20)
        } finally {
            if (current !== bitmap) current.recycle()
            bitmap.recycle()
        }
    }

    /** The largest quality whose JPEG still fits, or null when even 20 does not. */
    private fun bestUnder(bitmap: Bitmap, targetBytes: Long): ByteArray? {
        var low = 20
        var high = 100
        var best: ByteArray? = null
        repeat(7) {
            val mid = (low + high) / 2
            val bytes = encode(bitmap, Bitmap.CompressFormat.JPEG, mid)
            if (bytes.size <= targetBytes) {
                best = bytes
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return best
    }

    fun convert(src: File, dst: File, format: String): Result {
        val bitmap = decode(src)
        try {
            val (compressFormat, quality) = when (format.trim().lowercase()) {
                "jpeg", "jpg" -> Bitmap.CompressFormat.JPEG to 92
                "png" -> Bitmap.CompressFormat.PNG to 100
                "webp" -> Bitmap.CompressFormat.WEBP_LOSSY to 90
                else -> throw Failed("الصيغة لازم تكون jpeg أو png أو webp")
            }
            return write(bitmap, dst, compressFormat, quality)
        } finally {
            bitmap.recycle()
        }
    }

    /** Opens a picture the way the phone would show it, EXIF rotation and all. */
    private fun decode(file: File): Bitmap {
        if (!file.isFile) throw Failed("الملف مش موجود")
        if (file.length() > MAX_INPUT_BYTES) throw Failed("الملف كبير كتير على المعالجة بالتليفون")
        val bitmap = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                if (info.size.width.toLong() * info.size.height.toLong() > MAX_PIXELS) {
                    throw Failed("الصورة كبيرة كتير على المعالجة بالتليفون")
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } catch (e: Failed) {
            throw e
        } catch (e: Exception) {
            // A HEIC the phone cannot open, or a file that is not a picture at all. The fallback
            // reads the file's own bounds first and decodes at a sample size worked out from them,
            // so a 50-megapixel photo cannot take the app's memory with it. A decode that still
            // runs out of memory is a picture this phone cannot process, said plainly.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            try {
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight) }
                ) ?: throw Failed("ما قدرت أفتح هالصورة")
            } catch (oom: OutOfMemoryError) {
                throw Failed("الصورة كبيرة كتير على المعالجة بالتليفون")
            }
        }
        return bitmap
    }

    private fun encode(bitmap: Bitmap, format: Bitmap.CompressFormat, quality: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val prepared = if (format == Bitmap.CompressFormat.JPEG && bitmap.hasAlpha()) {
            flatten(bitmap)
        } else {
            bitmap
        }
        try {
            prepared.compress(format, quality, out)
        } finally {
            if (prepared !== bitmap) prepared.recycle()
        }
        return out.toByteArray()
    }

    private fun write(bitmap: Bitmap, dst: File, format: Bitmap.CompressFormat, quality: Int): Result {
        val bytes = encode(bitmap, format, quality)
        dst.parentFile?.mkdirs()
        FileOutputStream(dst).use { it.write(bytes) }
        return Result(dst, bitmap.width, bitmap.height, dst.length())
    }

    /** JPEG has no transparency, so a cut-out or a PNG goes onto white rather than black. */
    private fun flatten(bitmap: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        return out
    }

    /**
     * The largest sample size that keeps a decode of [width]x[height] inside [MAX_PIXELS].
     *
     * BitmapFactory takes powers of two; anything else is rounded down to one anyway. A picture
     * of unknown size (bounds 0) is decoded whole.
     */
    internal fun sampleFor(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while ((width.toLong() / sample) * (height.toLong() / sample) > MAX_PIXELS) sample *= 2
        return sample
    }

    /** The size of a picture without decoding it, for the crop screen and for tests. */
    fun sizeOf(file: File): Pair<Int, Int>? = runCatching {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth > 0 && options.outHeight > 0) options.outWidth to options.outHeight else null
    }.getOrNull()

    /** Kept for the crop screen: a rectangle that stays inside the picture. */
    fun clampRect(width: Int, height: Int, x: Int, y: Int, w: Int, h: Int): Rect {
        val left = x.coerceIn(0, (width - 1).coerceAtLeast(0))
        val top = y.coerceIn(0, (height - 1).coerceAtLeast(0))
        val right = (left + w.coerceIn(1, width)).coerceIn(left + 1, width)
        val bottom = (top + h.coerceIn(1, height)).coerceIn(top + 1, height)
        return Rect(left, top, right, bottom)
    }
}
