package com.manzouma.app.data

/**
 * What he asks for in words, without a button: a voice note turned into text, or words read
 * aloud. Both live only in language — there is no control for either anywhere in the app.
 */
object VoiceAsks {

    /** A word that means transcribe on its own, with nothing else needed. */
    private val STRONG_CUES = listOf("فرّغ", "فرغ", "تفريغ", "للنص", "لنص", "transcribe")
    /** «حوّلي» alone could be anything: it needs a target beside it. */
    private val WEAK_CUES = listOf("حوّلي", "حوّل", "حولي", "حول", "convert")
    private val TRANSCRIBE_TARGETS = listOf("نص", "صوت", "مقطع", "voice", "audio", "text")

    // «لصوت» is not a cue on its own: it sits inside «الصوت», so every sentence about the
    // voice ("محرك الصوت عندك") was read as "read this aloud" and answered with a voice
    // failure instead of an answer. A cue here must be a request, not a word that can appear
    // inside an ordinary noun.
    private val READ_CUES = listOf(
        "اقرأي", "اقري", "اقرأ", "قوليلي بصوت", "قولي بصوت", "بصوتك اقرأ",
        // A phrase, not the bare «لصوت»: that fragment sits inside «الصوت», and it made every
        // sentence about the voice read as "read this aloud" (his 30 Dec defect).
        "حوّلي النص", "حوّلي نص", "حولي النص", "حولي نص",
        "read aloud", "read it"
    )
    private val READ_PREFIXES = listOf(
        "النص ده", "النص دي", "النص", "ده", "دي", "لصوت", "بصوتك", "بصوتك لي"
    )

    /**
     * He wants to hear her rather than read her. The words live in [VoiceLexicon], one file with
     * its own tests, so a new word never means touching the reply path.
     */
    fun wantsVoiceReply(text: String): Boolean = VoiceLexicon.wantsVoiceReply(text)

    /** «حوّليها لنص» / «فرّغيلي الصوت» / «حوّليلي المقطع ده لنص»: a request to transcribe. */
    fun asksForTranscription(text: String): Boolean {
        val lowered = text.lowercase()
        if (STRONG_CUES.any { lowered.contains(it) }) return true
        val target = TRANSCRIBE_TARGETS.any { lowered.contains(it) }
        return target && WEAK_CUES.any { lowered.contains(it) }
    }

    /**
     * «اقرأيلي النص ده» / «حوّلي النص ده لصوت»: the words to read, or null when he did not ask.
     * When he points at a message instead of giving the words, [previous] is what gets read.
     */
    fun readAloud(text: String, previous: String? = null): String? {
        val lowered = text.lowercase()
        if (READ_CUES.none { lowered.contains(it) }) return null
        var rest = text
        for (mark in listOf(
            "اقرأيلي", "اقرأي", "اقريلي", "اقري", "اقرأ", "قوليلي", "قولي",
            "حوّلي النص", "حوّلي نص", "read aloud", "read it"
        )) {
            if (rest.contains(mark)) {
                rest = rest.substringAfter(mark).trim()
                break
            }
        }
        for (prefix in READ_PREFIXES) {
            if (rest.startsWith(prefix)) rest = rest.removePrefix(prefix).trim()
        }
        rest = rest.trimStart(':', '،', ' ', '-')
        if (rest == "لصوت" || rest.isBlank()) return previous?.takeIf { it.isNotBlank() }
        return rest.takeIf { it.length >= 3 } ?: previous?.takeIf { it.isNotBlank() }
    }
}
