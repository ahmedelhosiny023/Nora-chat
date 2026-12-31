package com.manzouma.app.data

/**
 * «١ رسايل جديدة» is not Arabic. The count in the thread's unread divider follows the
 * language's own numbers: one message, two, three to ten, and eleven and up (review,
 * ١٥ ديسمبر).
 */
fun newMessagesLabel(count: Int, lang: AppLanguage): String {
    val n = if (count < 0) 0 else count
    return if (lang == AppLanguage.AR) {
        when {
            n == 1 -> "رسالة جديدة"
            n == 2 -> "رسالتين جديدتين"
            n in 3..10 -> "${n.toArabicDigits()} رسايل جديدة"
            else -> "${n.toArabicDigits()} رسالة جديدة"
        }
    } else {
        when (n) {
            1 -> "1 new message"
            else -> "$n new messages"
        }
    }
}

/** The count the way the app writes it in Arabic: ١٣, not 13. */
fun Int.toArabicDigits(): String {
    val digits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return toString().map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}

fun Long.toArabicDigits(): String = toString().toArabicDigits()

fun String.toArabicDigits(): String =
    map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
