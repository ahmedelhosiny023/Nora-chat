package com.manzouma.app.data

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * «حفظ» on a picture or a video: the file is written into the phone's own gallery, in a
 * folder of the app's name, and the phone is told about it so it shows up at once.
 *
 * minSdk is 33, so the scoped-storage path is the only one that runs: no permission is
 * asked for, and the app never writes outside the folders it names here.
 */
object GallerySaver {

    /** Where a saved picture goes: Pictures/المنظومة, and Movies/المنظومة for a video. */
    fun folderFor(isVideo: Boolean): String =
        if (isVideo) "${Environment.DIRECTORY_MOVIES}/المنظومة"
        else "${Environment.DIRECTORY_PICTURES}/المنظومة"

    /**
     * Writes the file at [path] into the gallery. Returns true only when the copy is
     * complete: the entry is inserted hidden, filled, then shown, so a half-written file
     * never appears in the gallery.
     */
    fun save(
        context: Context,
        path: String,
        isVideo: Boolean,
        displayName: String,
        mimeType: String? = null
    ): Boolean {
        val source = File(path)
        if (!source.isFile || source.length() <= 0L) return false
        val resolver = context.contentResolver
        val collection = if (isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val name = displayName.ifBlank { source.name }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folderFor(isVideo))
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            val type = mimeType ?: when (source.extension.lowercase()) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "mp4" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "3gp" -> "video/3gpp"
                else -> if (isVideo) "video/*" else "image/*"
            }
            put(MediaStore.MediaColumns.MIME_TYPE, type)
        }
        val uri = runCatching { resolver.insert(collection, values) }
            .onFailure { android.util.Log.w("Manzouma", "GallerySaver.kt: insert failed", it) }
            .getOrNull() ?: return false
        val copied = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
        if (!copied) {
            runCatching { resolver.delete(uri, null, null) }
            .onFailure { android.util.Log.w("Manzouma", "GallerySaver.kt:save failed", it) }
            return false
        }
        val shown = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        runCatching { resolver.update(uri, shown, null, null) }
        .onFailure { android.util.Log.w("Manzouma", "GallerySaver.kt:save failed", it) }
        return true
    }
}
