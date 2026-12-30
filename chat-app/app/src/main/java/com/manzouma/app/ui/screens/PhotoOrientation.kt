package com.manzouma.app.ui.screens

/**
 * The photo turned the way its EXIF says it was taken. Anything the reader cannot answer
 * leaves the picture exactly as it was decoded.
 */
internal fun exifTurned(path: String, bitmap: android.graphics.Bitmap): android.graphics.Bitmap =
    runCatching {
        val orientation = androidx.exifinterface.media.ExifInterface(path)
            .getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
            )
        val degrees = when (orientation) {
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) {
            bitmap
        } else {
            val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
            android.graphics.Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
        }
    }.onFailure {
        android.util.Log.w("Manzouma", "ChatPanel.kt: the photo orientation could not be read", it)
    }.getOrDefault(bitmap)
