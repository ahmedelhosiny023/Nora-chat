package com.manzouma.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** What a row in the media library is. The five tabs, in the order they are drawn. */
enum class MediaKind { IMAGE, VIDEO, VOICE, FILE, LINK }

/**
 * One thing the media library lists: an attachment he sent in the chat, or a link that came
 * in a message. [id] is the item's own key — a message can carry one attachment and any
 * number of links, so the message id alone is not enough.
 */
data class MediaItem(
    val id: String,
    val messageId: String,
    val kind: MediaKind,
    val name: String,
    // The message's own time label: the library has no clock of its own.
    val date: String,
    // Read off the file when it is still on disk, 0 when it is not. A link has no size.
    val sizeBytes: Long,
    val path: String,
    val durationMs: Long = 0L,
    val link: String? = null
)

/**
 * What he removed from the library.
 *
 * Kept apart from the chat on purpose: taking a photo out of the library does not touch the
 * message it came from, so the thread reads exactly as it did. Nothing leaves the device;
 * the shape is the one a remote store would fill.
 */
class ChatMediaStore {
    private val hidden = mutableStateMapOf<String, Boolean>()

    /**
     * Bumped on every change. The library reads itself off the chat once per change instead
     * of once per recomposition, so the read is keyed on this (١٧ ديسمبر).
     */
    var revision by mutableIntStateOf(0)
        private set

    fun isHidden(id: String): Boolean = hidden[id] == true

    fun hide(ids: Collection<String>) {
        ids.forEach { hidden[it] = true }
        revision++
    }

    /** Clears the whole library: the chat's own clear takes the media with it. */
    fun clear() {
        hidden.clear()
        revision++
    }
}

private val LinkPattern = Regex("""https?://[^\s]+""")

/**
 * The library, read off the chat: every attachment he sent, and every link in a message,
 * minus what he removed from the library.
 */
/** Everything that sat after the removed item slides up one place. */
private fun shiftAfterRemoval(removed: Int, byPath: MutableMap<String, Int>) {
    byPath.keys.forEach { key ->
        val at = byPath[key] ?: return@forEach
        if (at > removed) byPath[key] = at - 1
    }
}

fun mediaItems(
    messages: List<ChatMessage>,
    store: ChatMediaStore,
    lang: AppLanguage = AppLanguage.AR
): List<MediaItem> {
    val out = mutableListOf<MediaItem>()
    // One file is one item, however many messages carry it: sending a library item into
    // the thread makes a second message that points at the same file, and the library
    // must not read that as a second picture (Ahmed, ١٤ ديسمبر). The item keeps the
    // newest message that carries the file, so «روح للرسالة» lands on the last one.
    val byPath = mutableMapOf<String, Int>()
    messages.forEach { message ->
        val attachment = message.attachment
        if (attachment != null) {
            val kind = when (attachment.kind) {
                ChatAttachmentKind.IMAGE -> MediaKind.IMAGE
                ChatAttachmentKind.VIDEO -> MediaKind.VIDEO
                ChatAttachmentKind.VOICE -> MediaKind.VOICE
                ChatAttachmentKind.FILE -> MediaKind.FILE
            }
            val name = attachment.displayName.ifBlank {
                attachment.path.substringAfterLast('/')
            }
            val id = "${message.id}#${kind.name}"
            val earlier = byPath[attachment.path]
            if (earlier != null) {
                // Seen before: the newer message takes the item's place in the list.
                out.removeAt(earlier)
                byPath.remove(attachment.path)
                shiftAfterRemoval(earlier, byPath)
            }
            if (!store.isHidden(id)) {
                byPath[attachment.path] = out.size
                out += MediaItem(
                    id = id,
                    messageId = message.id,
                    kind = kind,
                    name = name,
                    date = message.timeLabel.get(lang),
                    sizeBytes = runCatching { File(attachment.path).length() }.getOrDefault(0L),
                    path = attachment.path,
                    durationMs = attachment.durationMs
                )
            }
        }
        LinkPattern.findAll(message.text.get(lang)).forEach { match ->
            val url = match.value
            val id = "${message.id}#link:${url.hashCode()}"
            if (!store.isHidden(id)) {
                out += MediaItem(
                    id = id,
                    messageId = message.id,
                    kind = MediaKind.LINK,
                    name = url,
                    date = message.timeLabel.get(lang),
                    sizeBytes = 0L,
                    path = "",
                    link = url
                )
            }
        }
    }
    return out
}

/**
 * The thread after those files are gone: the messages keep their place and lose only their
 * attachment. Kept as a plain function so the rule can be checked without a device.
 */
fun withoutAttachments(messages: List<ChatMessage>, messageIds: Set<String>): List<ChatMessage> =
    if (messageIds.isEmpty()) messages
    else messages.map { if (it.id in messageIds) it.copy(attachment = null) else it }
