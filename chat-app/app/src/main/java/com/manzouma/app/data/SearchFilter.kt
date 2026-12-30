package com.manzouma.app.data

/**
 * What the search chips ask for: the kind of thing a hit is, who said it, how far back, and
 * whether to stay inside the topic that is open (أحمد، بنود ٣٩ و٤٠ و٧٩). Kept out of the
 * composable so the filter is a function that can be tested on its own.
 */
data class SearchFilter(
    /** Empty means every kind. Values: image, video, voice, file, link, text. */
    val kinds: Set<String> = emptySet(),
    /** "nora", "me", or null for anyone. */
    val sender: String? = null,
    /** How far back the hit may be, in days; 0 means any time. */
    val days: Int = 0,
    /** The topic that is open, when there is one. */
    val topicId: String? = null,
    /** Only hits inside the open topic. */
    val inTopicOnly: Boolean = false
)

/** The kind of a message, the way the chips name it. */
fun searchKindOf(message: ChatMessage): String = when {
    message.attachment?.kind == ChatAttachmentKind.IMAGE -> "image"
    message.attachment?.kind == ChatAttachmentKind.VIDEO -> "video"
    message.attachment?.kind == ChatAttachmentKind.VOICE -> "voice"
    message.attachment != null -> "file"
    Regex("https?://").containsMatchIn(
        message.text.get(AppLanguage.AR) + " " + message.text.get(AppLanguage.EN)
    ) -> "link"
    else -> "text"
}

/** The hits the chips leave on screen. A hit with no time of its own is never hidden by age. */
fun applySearchFilter(
    hits: List<ChatSearchHit>,
    filter: SearchFilter,
    nowMs: Long
): List<ChatSearchHit> = hits.filter { hit ->
    val kind = searchKindOf(hit.message)
    val senderOk = when (filter.sender) {
        "nora" -> hit.message.isFromNora
        "me" -> !hit.message.isFromNora
        else -> true
    }
    val periodOk = filter.days <= 0 ||
        hit.message.sentAt <= 0L ||
        nowMs - hit.message.sentAt <= filter.days * 24L * 60 * 60 * 1000
    (filter.kinds.isEmpty() || kind in filter.kinds) &&
        senderOk && periodOk &&
        (!filter.inTopicOnly || filter.topicId == null || hit.message.topic == filter.topicId)
}
