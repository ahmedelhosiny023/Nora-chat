package com.manzouma.app.data

/**
 * «افتحي الذاكرة»: a page he asks for in words.
 *
 * The pages already open from the header menu, and that stays as it is. This is the other
 * way in: he says it, and the page opens — no new control, because a page that can be asked
 * for does not need one.
 *
 * It is deliberately strict: an opening word and the page's own name, both. «افتحي الملف»
 * is about a file he attached, not about the media library, so it is not caught here.
 */
object ScreenAsks {

    /** The pages, by the words he uses for them. */
    private val PAGES = linkedMapOf(
        "memory" to listOf("الذاكرة", "ذاكرة", "memory"),
        "reminders" to listOf("التذكيرات", "تذكيرات", "التذكير", "reminders"),
        "media" to listOf("الوسائط", "المكتبة", "الملفات", "media", "library"),
        "topics" to listOf("المواضيع", "الموضوعات", "topics"),
        "settings" to listOf("الإعدادات", "الاعدادات", "الضبط", "settings")
    )

    /** The words that mean "open". */
    private val OPENING = listOf(
        "افتحي", "افتح", "وريني", "ورّيني", "فرجيني", "روحيني", "وديني", "خديني",
        "open", "show me", "show"
    )

    /** The words that mean "close what is open". */
    private val CLOSING = listOf("اقفلي", "اقفل", "سكري", "سكّري", "close")

    /** The page he asked for, «close» for the open one, or null when he asked for none. */
    fun pageIn(text: String): String? {
        val message = text.trim().lowercase()
        if (message.isEmpty()) return null
        val page = PAGES.entries.firstOrNull { (_, words) ->
            words.any { message.contains(it.lowercase()) }
        }?.key
        if (page != null && OPENING.any { message.contains(it) }) return page
        if (page == null && CLOSING.any { message.contains(it) }) return "close"
        return null
    }
}
