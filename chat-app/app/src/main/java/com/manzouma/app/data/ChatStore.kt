package com.manzouma.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The thread on disk: one JSON file under the app's own folder, written whole on every
 * change. The thread is small (one conversation, paged by the page itself), so a whole
 * rewrite costs nothing and never leaves half a message behind: the write lands in a
 * temporary file first and only then takes the real name.
 *
 * Nothing here knows about the model. It stores what was said, who said it, which topic it
 * belongs to, and the order it came in.
 */
class ChatStore(dir: File) {

    private val folder: File = dir.also { if (!it.exists()) it.mkdirs() }
    private val file: File = File(folder, "thread.json")
    private val lock = Any()

    fun load(): List<ChatMessage> = synchronized(lock) {
        if (!file.isFile) return emptyList()
        val messages = runCatching {
            val text = readFile()
            if (text.isBlank()) return@runCatching emptyList()
            val array = JSONArray(text)
            (0 until array.length())
                .mapNotNull { index -> runCatching { read(array.getJSONObject(index)) }.getOrNull() }
                .sortedBy { it.seq }
        }.getOrElse { emptyList() }
        // A thread that is there but cannot be opened - a keystore key that is gone, a file
        // damaged on the way - is kept beside itself before anything can save over it. The page
        // then starts empty, but his thread still exists on the phone to be recovered.
        if (messages.isEmpty() && file.length() > 0L) keepUnreadable()
        messages
    }

    /** The unreadable thread, copied aside once. Never deletes the original. */
    private fun keepUnreadable() {
        runCatching {
            val copy = File(folder, "thread.unreadable-" + System.currentTimeMillis() + ".json")
            if (!copy.exists()) file.copyTo(copy, overwrite = true)
        }
    }

    fun saveAll(messages: List<ChatMessage>) = synchronized(lock) {
        val array = JSONArray()
        messages.sortedBy { it.seq }.forEach { array.put(write(it)) }
        AtomicFile.write(file) { NoraCipher.seal(array.toString().toByteArray(Charsets.UTF_8)) }
    }

    fun clear() = synchronized(lock) {
        runCatching { if (file.exists()) file.delete() }
    }

    /**
     * The thread as text: sealed if it was written by this version, read as it is if it is
     * one of the plain files from before, and re-sealed the next time anything is saved.
     */
    private fun readFile(): String {
        val bytes = file.readBytes()
        if (bytes.isEmpty()) return ""
        return if (NoraCipher.isSealed(bytes)) {
            String(NoraCipher.open(bytes), Charsets.UTF_8)
        } else {
            String(bytes, Charsets.UTF_8)
        }
    }

    private fun write(message: ChatMessage): JSONObject = JSONObject().apply {
        put("id", message.id)
        message.actionLabel?.let {
            put("aAr", it.ar)
            put("aEn", it.en)
        }
        message.actionUrl?.let { put("aUrl", it) }
        put("ar", message.text.ar)
        put("en", message.text.en)
        put("nora", message.isFromNora)
        put("tAr", message.timeLabel.ar)
        put("tEn", message.timeLabel.en)
        put("seq", message.seq)
        put("sentAt", message.sentAt)
        put("topicId", message.topicId ?: JSONObject.NULL)
        put("replyToId", message.replyToId ?: JSONObject.NULL)
        put("deletedForAll", message.deletedForAll)
        put("deletedForMe", message.deletedForMe)
        put("edited", message.edited)
        put("editHistory", JSONArray(message.editHistory))
        put("forwardedFrom", message.forwardedFrom ?: JSONObject.NULL)
        put("expiresAt", message.expiresAt)
        message.attachment?.let { put("attachment", writeAttachment(it)) }
        if (message.attachments.isNotEmpty()) {
            put(
                "attachments",
                JSONArray().apply { message.attachments.forEach { put(writeAttachment(it)) } }
            )
        }
    }

    private fun writeAttachment(item: ChatAttachment): JSONObject = JSONObject().apply {
        put("kind", item.kind.name)
        put("path", item.path)
        put("name", item.displayName)
        put("duration", item.durationMs)
    }

    private fun read(json: JSONObject): ChatMessage {
        val attachment = json.optJSONObject("attachment")?.let { readAttachment(it) }
        val album = json.optJSONArray("attachments")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { readAttachment(it) }
            }
        }.orEmpty()
        return ChatMessage(
            id = json.getString("id"),
            text = BiText(json.optString("ar"), json.optString("en")),
            isFromNora = json.optBoolean("nora", false),
            timeLabel = BiText(json.optString("tAr"), json.optString("tEn")),
            attachment = attachment,
            attachments = album,
            replyToId = json.optString("replyToId").takeIf { it.isNotBlank() && it != "null" },
            deletedForAll = json.optBoolean("deletedForAll", false),
            deletedForMe = json.optBoolean("deletedForMe", false),
            edited = json.optBoolean("edited", false),
            editHistory = json.optJSONArray("editHistory")?.let { array ->
                (0 until array.length()).map { array.optString(it) }
            }.orEmpty(),
            forwardedFrom = json.optString("forwardedFrom")
                .takeIf { it.isNotBlank() && it != "null" },
            seq = json.optLong("seq", 0L),
            topicId = json.optString("topicId").takeIf { it.isNotBlank() && it != "null" },
            sentAt = json.optLong("sentAt", 0L),
            expiresAt = json.optLong("expiresAt", 0L),
            actionLabel = json.optString("aAr").takeIf { it.isNotBlank() }?.let {
                BiText(it, json.optString("aEn", it))
            },
            actionUrl = json.optString("aUrl").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    private fun readAttachment(json: JSONObject): ChatAttachment = ChatAttachment(
        kind = runCatching { ChatAttachmentKind.valueOf(json.optString("kind")) }
            .getOrDefault(ChatAttachmentKind.FILE),
        path = json.optString("path"),
        displayName = json.optString("name"),
        durationMs = json.optLong("duration", 0L)
    )
}
