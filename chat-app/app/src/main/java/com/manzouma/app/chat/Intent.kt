package com.manzouma.app.chat

/**
 * What kind of thing he just said.
 *
 * The first step of the loop, and it comes before anything else: a question is answered, a
 * request is done, a correction is taken, a complaint is answered about what actually happened,
 * a greeting is greeted, and a follow-up continues the conversation instead of restarting it.
 *
 * Nothing here decides wording - no sentence is stored. It only decides what the app does next,
 * and whether there is a real fact to go and look for.
 */
enum class Intent {
    GREETING,
    QUESTION,
    ACTION,
    CORRECTION,
    COMPLAINT,
    FOLLOW_UP,
    OTHER;

    /** True when there is a piece of information worth looking for in his own records. */
    val mayNeedLookup: Boolean
        get() = this == QUESTION || this == FOLLOW_UP
}

object Intents {

    /** Words that are a greeting by themselves, including his way of calling her. */
    private val GREETING_WORDS = listOf(
        "هاي", "هلا", "مرحبا", "أهلا", "اهلا", "صباح", "مساء", "يا", "نورا", "hi", "hello",
        "الخير", "النور", "good", "morning", "evening"
    )
    private val GREETINGS = listOf(
        "هاي", "هلا", "مرحبا", "أهلا", "اهلا", "صباح", "مساء", "يا نورا", "يانورا", "hi", "hello"
    )
    private val COMPLAINTS = listOf(
        "بيفشل", "مش شغال", "ما بيشتغل", "مش بيتشتغل", "زفت", "وحش", "بطيء", "ثقيل", "مقلوب",
        "غلط", "مش راضي", "باظ", "failed", "not working", "broken"
    )
    private val CORRECTIONS = listOf(
        "لأ", "لا يا", "مش كده", "مش صح", "غلط يا", "قصدي", "أقصد", "اقصد", "بالعكس"
    )
    // A request to do something, in his words. Arabic verbs arrive with a prefix ("اصلح",
    // "نصلح"), so the plain stem alone would miss the commonest form.
    private val ACTION_HEADS = listOf(
        "عايز", "عاوز", "محتاج", "مطلوب", "ممكن", "يلا", "تعالى", "خلي"
    )
    private val ACTIONS = listOf(
        "اعمل", "اعملي", "سوي", "سويلي", "ابعت", "ابعتي", "احفظ", "احفظي", "افتح", "افتحي",
        "اقرأ", "اقرأي", "نزّل", "نزل", "حمّل", "حمل", "صلح", "صلحي", "ظبط", "ركب",
        "اصلح", "أصلح", "نصلح", "يصلح", "تصلح", "اعمل", "سجل", "سجلي",
        "make", "send", "open", "save", "fix", "build", "download"
    )
    private val QUESTION_HEADS = listOf(
        "ايه", "إيه", "شو", "فين", "وين", "امتى", "إمتى", "متى", "مين", "كام", "ليش", "ليه",
        "ازاي", "إزاي", "كيف", "هل", "تعرفي", "تعرف", "بتعرفي", "تقدر", "تقدري",
        "what", "when", "where", "who", "why", "how", "can", "do you", "does"
    )

    /** The message as words, normalized once: no diacritics, no punctuation, lowercase. */
    private fun tokens(text: String): List<String> =
        RecordLookup.normalize(text).split(' ').filter { it.isNotBlank() }

    /** A cue matches as a whole word or as a phrase of consecutive words - never inside one. */
    private fun hasCue(words: List<String>, cue: String): Boolean {
        val wanted = RecordLookup.normalize(cue).split(' ').filter { it.isNotBlank() }
        if (wanted.isEmpty() || wanted.size > words.size) return false
        return (0..words.size - wanted.size).any { start ->
            wanted.indices.all { words[start + it] == wanted[it] }
        }
    }

    /** True when every word left is one of the greeting's own words (his name included). */
    private fun onlyGreeting(words: List<String>): Boolean =
        words.all { word -> GREETING_WORDS.any { it == word } }

    /**
     * The classification, in one place, so every path agrees on what a message is.
     *
     * Whole words only: Claude's review found that a fragment match made "وحشتيني" a complaint
     * (it contains "وحش"), "كاميرا" a question (it contains "كام") and "لأن" a correction. A
     * greeting that carries a request ("يا نورا ابعتي الملف") is the request, not a greeting.
     */
    fun of(text: String, hasHistory: Boolean): Intent {
        val raw = text.trim()
        if (raw.isEmpty()) return Intent.OTHER
        if (raw.none { it.isLetterOrDigit() }) return Intent.OTHER

        var words = tokens(raw)
        if (words.isEmpty()) return Intent.OTHER

        // A greeting in front of a request is the request: take the greeting off and read on.
        if (GREETINGS.any { hasCue(words, it) }) {
            if (onlyGreeting(words)) {
                return if (hasHistory && words.size > 4) Intent.FOLLOW_UP else Intent.GREETING
            }
            words = words.filterNot { word -> GREETING_WORDS.any { it == word } }
            if (words.isEmpty()) return Intent.GREETING
        }

        if (COMPLAINTS.any { hasCue(words, it) }) return Intent.COMPLAINT
        if (CORRECTIONS.any { hasCue(words, it) }) return Intent.CORRECTION
        // A question is asked before a verb is obeyed: "ازاي اعمل كيكة؟" is a question.
        if (raw.contains('?') || raw.contains('؟')) return Intent.QUESTION
        if (QUESTION_HEADS.any { hasCue(words, it) }) return Intent.QUESTION
        if (ACTION_HEADS.any { hasCue(words, it) }) return Intent.ACTION
        if (ACTIONS.any { hasCue(words, it) }) return Intent.ACTION
        return if (hasHistory) Intent.FOLLOW_UP else Intent.OTHER
    }
}
