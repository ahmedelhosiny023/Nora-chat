package com.manzouma.app.data

/** The ceiling on one file in the chat (أحمد، بند ٨٩). */
const val MAX_ATTACHMENT_BYTES = 200L * 1024L * 1024L

/** Why a picked file was not sent. */
enum class AttachmentRefusal { TOO_LARGE, NO_SPACE }

/**
 * Null when the file can be copied; otherwise the reason it cannot, decided before anything
 * is written (أحمد، بند ٨٨ و٨٩). A size of -1 means the source did not say how big it is, and
 * then only the room on the device can refuse it.
 */
fun attachmentRefusal(sizeBytes: Long, freeBytes: Long): AttachmentRefusal? = when {
    sizeBytes > MAX_ATTACHMENT_BYTES -> AttachmentRefusal.TOO_LARGE
    sizeBytes > 0 && freeBytes < sizeBytes -> AttachmentRefusal.NO_SPACE
    else -> null
}
