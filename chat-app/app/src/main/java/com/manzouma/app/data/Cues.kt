package com.manzouma.app.data

/**
 * Does the message really say this cue?
 *
 * The chat acts on his words without asking the model first - a save, a reminder, a document -
 * so a cue that fires on the wrong message does something he did not ask for. An Arabic cue is
 * matched inside the word, because Arabic carries its particles on the word itself: «بصوتك» and
 * «والرابط» have to count. A Latin cue is matched as a whole word, because a substring is not
 * the word: "password" contains "word", and a message about a password must not produce a Word
 * document.
 */
object Cues {

    fun mentions(lowered: String, cue: String): Boolean {
        if (cue.isEmpty()) return false
        if (cue.any { it.code > 127 }) return lowered.contains(cue)
        val whole = Regex("(^|[^a-z0-9])" + Regex.escape(cue) + "([^a-z0-9]|$)")
        return whole.containsMatchIn(lowered)
    }

    /** The first cue in [cues] the message really says, if any. */
    fun first(lowered: String, cues: List<String>): String? = cues.firstOrNull { mentions(lowered, it) }
}
