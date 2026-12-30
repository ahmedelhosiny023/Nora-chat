package com.manzouma.app.data

/**
 * Does he want to hear her, or read her?
 *
 * His correction, 30 Dec: «ادّيها قاموس كامل» - a five-word cue list was the wrong shape. This is
 * the lexicon: the words he actually types, in Egyptian and Levantine spellings, with and without
 * hamza, with the misspellings that come out of a phone keyboard. Adding a word here is the whole
 * change; the reply path never needs touching.
 *
 * The rules, in the order they are applied:
 *  1. A denial wins: «ما تحكيش»، «بلا صوت»، «بالكتابة» switch voice OFF even if a voice word is
 *     in the sentence.
 *  2. A phrase that can only mean "speak to me" is a request on its own.
 *  3. A bare voice word («صوت»، «بالكلام») is a request only beside a request verb - otherwise
 *     «محرك الصوت شغال؟» would start talking at him (the 30 Dec defect).
 *  4. Spelling is normalised first (hamza, ta marbuta, alef maqsura, diacritics, tatweel), so
 *     «بالصوت» / «بالصوت» / «بصوت» are one thing and «ڤويس» / «فويز» / «فويس» are one thing.
 */
object VoiceLexicon {

    /** Normalise the spelling so one cue covers the way he actually types it. */
    fun norm(text: String): String {
        val out = StringBuilder(text.length)
        for (ch in text.lowercase()) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
                'ى' -> out.append('ي')
                'ة' -> out.append('ه')
                'ؤ' -> out.append('و')
                'ئ' -> out.append('ي')
                // A Persian/Arabic keyboard hands back the Farsi yeh (U+06CC) and the keheh
                // (U+06A9) instead of ي and ك, so «فویس» was a different word from «فويس» and
                // his ask «عرفي نفسك ب فویس» was not recognised. Same letters, same word.
                '\u06CC' -> out.append('ي')
                '\u06A9' -> out.append('ك')
                '\u06C1' -> out.append('ه')
                '\u06D5' -> out.append('ه')
                'ڤ' -> out.append('ف')
                'ـ' -> {}
                in '\u064B'..'\u065F' -> {}
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    /** Phrases that can only mean "answer me with your voice". */
    private val ASKS = listOf(
        "بصوتك", "بصوتك الطبيعي", "صوتك الطبيعي", "بصوت", "بالصوت", "صوتك", "صوتها", "صوتي",
        "سمعيني", "اسمعيني", "اسمعني", "سمعني", "سمعيني صوتك",
        "احكي", "احكيللي", "احكيلي", "تحكي", "تكلمي", "تكلميني", "اتكلمي", "تكلم",
        "كلميني", "كلمني", "ردي بصوت", "رد بصوت", "ردي", "انطقي", "نطقي",
        "رساله صوتيه", "رساله صوتيه", "تسجيل صوت", "تسجيلك", "بصوت عالي",
        "مش شات", "مش شاتنج", "مش كتابه", "مش نص", "بلاش كتابه", "بلا كتابه", "بدون كتابه",
        "بالفون", "عالفون", "عالفون", "بالمكالمه", "مكالمه صوتيه",
        "فويس", "فويز", "voice", "voice note", "audio", "بصوت مسموع"
    )

    /** Voice words that need a request verb beside them. */
    private val SOFT = listOf("صوت", "بالكلام", "كلام", "نطق")

    /** The verbs that turn a soft word into a request. */
    private val VERBS = listOf(
        "قولي", "قول", "قوليلي", "عرفي", "احكي", "كلمني", "ردي", "رد", "اسمعيني", "سمعيني",
        "تكلمي", "اتكلمي", "نطقي", "انطقي", "جاوبي", "جاوب", "اتكلم", "say", "tell"
    )

    /** Anything that switches voice OFF, whatever else is in the sentence. */
    private val DENIES = listOf(
        "ما تحكيش", "متحكيش", "متتكلميش", "ما تتكلميش", "بلاش صوت", "بلا صوت", "من غير صوت",
        "بدون صوت", "مش عايز صوت", "مش عاوز صوت", "بالكتابه", "اكتبي بدل", "كتابه بس",
        "نص بس", "مش صوت", "بدون كلام", "من غير كلام"
    )

    /**
     * Phrases so clear that even a question mark does not soften them: «ممكن تقوليها بصوتك؟» is
     * still a request for a voice.
     */
    private val STRONG = listOf(
        "بصوتك", "بصوتك الطبيعي", "فويس", "فويز", "مش شات", "مش كتابه", "بالفون", "عالفون",
        "رساله صوتيه", "سمعيني", "اسمعيني", "بصوت عالي", "بالمكالمه", "بصوت مسموع"
    )

    /**
     * A denial that is itself negated means the opposite. «عرفي نفسك بالصوت مش بالكتابة» was read as
     * a denial because it contains «بالكتابة» — the «مش» in front of it was ignored, so the voice
     * request never reached the voice engine. His sentence, 30 Dec.
     */
    private val NEGATED_DENIALS = listOf(
        "مش بالكتابه", "مو بالكتابه", "مش كتابه", "مو كتابه", "مش نص", "مو نص"
    )

    fun wantsVoiceReply(text: String): Boolean {
        var t = norm(text)
        if (t.isBlank()) return false
        var forced = false
        for (nd in NEGATED_DENIALS) {
            val n = norm(nd)
            if (t.contains(n)) {
                forced = true
                t = t.replace(n, " ")
            }
        }
        if (t.isBlank()) return forced
        if (DENIES.any { t.contains(norm(it)) }) return false
        if (forced) return true
        val strong = STRONG.any { t.contains(norm(it)) }
        // A question about the voice is a question, not an instruction: «محرك الصوت شغال؟» and
        // «امتى هتتكلمي؟» must not start her talking. A strong phrase overrides the question mark.
        if (!strong && (t.contains("؟") || t.contains("?"))) return false
        if (ASKS.any { t.contains(norm(it)) }) return true
        return SOFT.any { t.contains(norm(it)) } && VERBS.any { t.contains(norm(it)) }
    }
}
