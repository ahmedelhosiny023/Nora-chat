package com.manzouma.app.data

import java.io.File

/**
 * إمتى الملف يتفتح على طول، وإمتى نسأل الأول.
 *
 * The media in this app live on the device, so there is nothing to download and nothing to
 * wait for — but a 300MB video still takes the phone a moment and a lot of memory to open.
 * Above [LARGE_FILE_BYTES] the page asks once, with the size in the question, before it
 * opens; under it, a tap opens as it always did.
 */
object MediaOpenPolicy {

    /** ٢٠ ميجا: تحت كده الفتح فوري، وفوقه بنسأل. */
    const val LARGE_FILE_BYTES = 20L * 1024L * 1024L

    /** The file's own size, or 0 when it cannot be read (a missing file is not "large"). */
    fun sizeOf(attachment: ChatAttachment): Long =
        runCatching { File(attachment.path).length() }.getOrDefault(0L)

    fun needsConfirmation(attachment: ChatAttachment): Boolean =
        sizeOf(attachment) > LARGE_FILE_BYTES

    /** «٤٥ ميجا» — the size the question shows, in the language on screen. */
    fun sizeLabel(bytes: Long, lang: AppLanguage): String {
        val mb = (bytes / (1024.0 * 1024.0))
        val rounded = if (mb >= 10) mb.toInt().toString() else String.format(java.util.Locale.US, "%.1f", mb)
        val digits = if (lang == AppLanguage.AR) {
            rounded.map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
        } else {
            rounded
        }
        return if (lang == AppLanguage.AR) "$digits ميجا" else "$digits MB"
    }
}
