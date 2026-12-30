package com.manzouma.app.data

enum class AppLanguage {
    AR, EN
}

data class BiText(
    val ar: String,
    val en: String
) {
    fun get(lang: AppLanguage): String = if (lang == AppLanguage.AR) ar else en
}

enum class TaskStatus(val label: BiText) {
    NEEDS_YOU(BiText("محتاجاك", "Needs You")),
    IN_PROGRESS(BiText("شغال", "Active")),
    WAITING(BiText("مستني", "Waiting")),
    DONE(BiText("خلص", "Done"))
}

data class TaskItem(
    val id: String,
    val title: BiText,
    val date: BiText,
    val status: TaskStatus,
    val note: BiText,
    val isPermanent: Boolean = false,
    val isHidden: Boolean = false,
    val isCancelled: Boolean = false
)

data class StandingRule(
    val id: String,
    val text: BiText
)

/** One style of the library: number, name and its body as paragraphs. Filled from the data source. */
data class VideoStyleSpec(
    val id: String,
    val number: BiText,
    val title: BiText,
    val lines: List<BiText> = emptyList()
)

/** A heading inside a dev-file section. [isGroup] marks a group heading that holds the ones after it. */
data class DevHeading(
    val text: BiText,
    val isGroup: Boolean = false
)

data class DevSection(
    val id: String,
    val number: BiText,
    val title: BiText,
    val summary: BiText,
    val body: BiText,
    val videoStyles: List<VideoStyleSpec> = emptyList(),
    val headings: List<DevHeading> = emptyList()
)

enum class DepartmentStatus(val label: BiText) {
    READY(BiText("جاهز", "Ready")),
    PARTIAL(BiText("جزئي", "Partial")),
    NEEDS_ACTIVATION(BiText("ناقص تفعيل", "Needs Setup")),
    /** No data read yet: the row shows no status at all. */
    UNSET(BiText("", ""))
}

enum class DepartmentIconKind {
    EXECUTIVE,
    CREATIVE,
    SCRIPTING,
    EDITING,
    DESIGN,
    APPS,
    AI_AUTOMATION,
    PUBLISHING,
    ANALYTICS,
    SALES,
    AUDIO,
    QA,
    RESEARCH
}

/** A tool's own state in the company page: connected / available / browser / not connected. */
enum class ToolStatus(val label: BiText) {
    CONNECTED(BiText("متوصلة", "Connected")),
    AVAILABLE(BiText("متاحة", "Available")),
    BROWSER(BiText("بالمتصفح", "Browser")),
    NOT_CONNECTED(BiText("مش متوصلة", "Not connected"))
}

data class CompanyTool(
    val id: String,
    val name: BiText,
    val status: ToolStatus,
    // Detail line under the name: a short description or the tool's own quota. May be empty.
    val quota: BiText
)

data class Department(
    val id: String,
    val name: BiText,
    val iconKind: DepartmentIconKind,
    val status: DepartmentStatus,
    val dailyQuota: BiText,
    val tools: List<CompanyTool>,
    val manager: BiText = BiText("", "")
)

/** What a chat message can carry besides its words. */
enum class ChatAttachmentKind { IMAGE, VIDEO, FILE, VOICE }

/**
 * A file he sent in the chat. [path] is the file's place in the app's own storage today;
 * when chat files are uploaded it becomes the download URL and nothing else changes.
 * [durationMs] is the voice note's length; it is 0 for everything else.
 */
data class ChatAttachment(
    val kind: ChatAttachmentKind,
    val path: String,
    val displayName: String = "",
    val durationMs: Long = 0L
)

data class ChatMessage(
    val id: String,
    val text: BiText,
    val isFromNora: Boolean,
    val timeLabel: BiText,
    // A photo, a video, a file or a voice note he sent. Null for a plain message.
    val attachment: ChatAttachment? = null,
    // An album: up to ten pictures or videos in one message, one caption, one bubble
    // (Ahmed, بند ٣٣). A single file keeps using [attachment]; this list is what a bubble
    // with more than one item carries.
    val attachments: List<ChatAttachment> = emptyList(),
    // The message this one answers, when he swiped one to reply (Ahmed, ١٣ ديسمبر).
    val replyToId: String? = null,
    // Removed from both sides: the thread keeps its place and says so (Ahmed, ١٤ ديسمبر).
    val deletedForAll: Boolean = false,
    // Removed from his own view only: it stays in the store for the other side.
    val deletedForMe: Boolean = false,
    // Edited after it was sent, with the versions before it, newest first.
    val edited: Boolean = false,
    val editHistory: List<String> = emptyList(),
    // بند ٦: who it came from when he forwards it: «محوّل من نورا» فوق الكلام.
    val forwardedFrom: String? = null,
    // Where it sits in the store, so a page can be read from the end backwards.
    val seq: Long = 0L,
    // The topic this message belongs to. Null means it starts one of its own: the first
    // message of a topic is its root, and every answer stays inside it (Ahmed, ١٤ ديسمبر).
    val topicId: String? = null,
    // When it was actually sent, in milliseconds since the epoch. The label under the
    // bubble is read from this, not written by hand: «الآن» was a fixed string, and a
    // message kept saying it days later (Ahmed, ١٤ ديسمبر).
    val sentAt: Long = 0L,
    // When the message removes itself, in milliseconds since the epoch; 0 means never
    // (Ahmed, بند ٦٥).
    val expiresAt: Long = 0L,
    // A button inside the bubble: the vault's secure page, or the one-time copy link. The
    // words stay above it and the URL stays below it, so a phone that will not open it still
    // has something to read. The secret itself is never in here.
    val actionLabel: BiText? = null,
    val actionUrl: String? = null
) {

    /** The topic this message lives in, whether it starts it or answers it. */
    val topic: String get() = topicId ?: id
}

/** The Arabic-Indic digits the page writes its numbers with. */
private val ArabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

private fun String.toArabicDigits(): String =
    map { if (it in '0'..'9') ArabicDigits[it - '0'] else it }.joinToString("")

private val ArabicMonths = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
)

/**
 * What the thread writes under a bubble: the clock for today, «امبارح» for yesterday, and
 * the date for anything older. Read from the message's own time at the moment it is drawn,
 * so it changes by itself as the day turns (Ahmed, ١٤ ديسمبر).
 */
/**
 * The line that separates one day from the next in the thread: «النهارده»، «امبارح»، or the
 * day's own date for anything older (Ahmed, بند ٢١). Empty when the message has no time.
 */
fun chatDayLabel(sentAt: Long, lang: AppLanguage, now: Long): String {
    if (sentAt <= 0L) return ""
    val zone = java.util.TimeZone.getDefault().toZoneId()
    val at = java.time.Instant.ofEpochMilli(sentAt).atZone(zone)
    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val day = at.toLocalDate()
    return when {
        day == today -> if (lang == AppLanguage.AR) "النهارده" else "Today"
        day == today.minusDays(1) -> if (lang == AppLanguage.AR) "امبارح" else "Yesterday"
        lang == AppLanguage.AR ->
            "${day.dayOfMonth.toString().toArabicDigits()} ${ArabicMonths[day.monthValue - 1]}"
        else -> "${day.dayOfMonth} " +
            day.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
    }
}

/** True when two moments fall on the same calendar day. */
fun sameChatDay(a: Long, b: Long): Boolean {
    if (a <= 0L || b <= 0L) return false
    val zone = java.util.TimeZone.getDefault().toZoneId()
    return java.time.Instant.ofEpochMilli(a).atZone(zone).toLocalDate() ==
        java.time.Instant.ofEpochMilli(b).atZone(zone).toLocalDate()
}

fun chatTimeLabel(sentAt: Long, lang: AppLanguage, now: Long): String {
    if (sentAt <= 0L) return ""
    val zone = java.util.TimeZone.getDefault().toZoneId()
    val at = java.time.Instant.ofEpochMilli(sentAt).atZone(zone)
    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val day = at.toLocalDate()
    val hour24 = at.hour
    val hour = when {
        hour24 % 12 == 0 -> 12
        else -> hour24 % 12
    }
    val minute = at.minute.toString().padStart(2, '0')
    val meridian = if (hour24 < 12) "ص" else "م"
    val clock = "$hour:$minute"
    return when {
        day == today -> if (lang == AppLanguage.AR) {
            "${clock.toArabicDigits()} $meridian"
        } else {
            "$clock ${if (hour24 < 12) "AM" else "PM"}"
        }
        day == today.minusDays(1) -> if (lang == AppLanguage.AR) {
            "امبارح ${clock.toArabicDigits()} $meridian"
        } else {
            "Yesterday $clock ${if (hour24 < 12) "AM" else "PM"}"
        }
        // An older message shows its time too. The date belongs to the day separator above the
        // message, and showing it again under the bubble put the same date twice around one
        // message (Ahmed's report, 30 Dec: «١٠ يناير» under the bubble and in the separator).
        else -> if (lang == AppLanguage.AR) {
            "${clock.toArabicDigits()} $meridian"
        } else {
            "$clock ${if (hour24 < 12) "AM" else "PM"}"
        }
    }
}

/**
 * One result of the chat's search: the message that matched, and the line before and after
 * it, so a hit is read in its own context (Ahmed, ١٤ ديسمبر).
 */
data class ChatSearchHit(
    val message: ChatMessage,
    val before: String = "",
    val after: String = ""
)

/** Everything a message carries, whether it is one file or an album. */
fun ChatMessage.allAttachments(): List<ChatAttachment> =
    if (attachments.isNotEmpty()) attachments else listOfNotNull(attachment)
