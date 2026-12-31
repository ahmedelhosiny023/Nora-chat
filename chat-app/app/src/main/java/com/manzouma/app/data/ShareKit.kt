package com.manzouma.app.data

import androidx.core.net.toUri
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * «مشاركة»: words, or files, go out to whichever app he picks from the phone's own share
 * sheet. Nothing is copied anywhere first — the sheet gets a readable handle on the file.
 */
object ShareKit {

    /** The words of one message or of a whole selection, as plain text. */
    fun shareText(context: Context, text: String) {
        if (text.isBlank()) return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launch(context, Intent.createChooser(send, null))
    }

    /**
     * Files he owns inside the app, handed to the sheet through the app's own provider, so
     * the other app can read them without any storage permission.
     */

    /** Only chat media is shared in place; anything else is copied to share staging first. */
    private fun shareable(context: Context, file: File): File? {
        val media = File(context.filesDir, "chat/media").canonicalFile
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return null
        if (canonical.path.startsWith(media.path + File.separator)) return canonical
        val staging = File(context.filesDir, "share").apply { mkdirs() }
        val safe = canonical.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "file" }
        val dest = File(staging, System.currentTimeMillis().toString() + "-" + safe)
        return runCatching { canonical.copyTo(dest, overwrite = false); dest }.getOrNull()
    }

    fun shareFiles(context: Context, paths: List<String>, text: String = "") {
        // The file and its uri travel together: a path that failed to convert used to stay
        // in the list while its uri did not, so the mime was read from a different file than
        // the one being shared (review, ١٥ ديسمبر).
        val shared = paths.mapNotNull { path ->
            runCatching {
                val raw = File(path)
                if (!raw.isFile) return@runCatching null
                val file = shareable(context, raw) ?: return@runCatching null
                file to FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }.onFailure {
                android.util.Log.w("Manzouma", "ShareKit.kt: a file could not be shared", it)
            }.getOrNull()
        }
        val uris = shared.map { it.second }
        if (uris.isEmpty()) {
            shareText(context, text)
            return
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeOf(shared.first().first.path)
                putExtra(Intent.EXTRA_STREAM, uris.first())
                if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text)
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        launch(context, Intent.createChooser(intent, null))
    }


    /** «افتح»: the file goes to the app that reads it, straight from the bubble (بند ٣٢). */
    fun openFile(context: Context, path: String, mime: String? = null) {
        val raw = File(path)
        if (!raw.isFile) return
        val file = shareable(context, raw) ?: return
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.onFailure {
            android.util.Log.w("Manzouma", "ShareKit.kt: the file could not be opened", it)
        }.getOrNull() ?: return
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime ?: mimeOf(path))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launch(context, view)
    }

    /** The file's own kind, for the line under its name: «PDF»، «صورة»، «فيديو»… */
    fun kindWord(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "PDF"
        "doc", "docx" -> "DOC"
        "xls", "xlsx" -> "XLS"
        "ppt", "pptx" -> "PPT"
        "zip", "rar", "7z" -> "ZIP"
        "txt" -> "TXT"
        "jpg", "jpeg", "png", "webp", "gif" -> "IMG"
        "mp4", "mkv", "3gp" -> "VID"
        "mp3", "m4a", "wav", "ogg" -> "AUD"
        else -> "FILE"
    }

    /** A file's size, in the unit that reads best. */
    fun sizeLabel(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }


    /**
     * A link opens in a tab over the app, not by leaving it (Ahmed, بند ٧٧), and in the
     * phone's browser when it has no tab to give.
     */
    fun openLink(context: Context, url: String) {
        runCatching {
            val tab = androidx.browser.customtabs.CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            if (context !is android.app.Activity) {
                tab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            tab.launchUrl(context, url.toUri())
        }.onFailure {
            runCatching {
                val view = Intent(Intent.ACTION_VIEW, url.toUri())
                if (context !is android.app.Activity) {
                    view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(view)
            }.onFailure {
                android.util.Log.w("Manzouma", "ShareKit.kt: the link could not be opened", it)
            }
        }
        .onFailure { android.util.Log.w("Manzouma", "ShareKit.kt:openLink failed", it) }
    }

    private fun mimeOf(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "doc" -> "application/msword"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "csv" -> "text/csv"
        "txt", "md" -> "text/plain"
        else -> "*/*"
    }

    private fun launch(context: Context, chooser: Intent) {
        runCatching {
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
        .onFailure { android.util.Log.w("Manzouma", "ShareKit.kt:launch failed", it) }
    }
}
