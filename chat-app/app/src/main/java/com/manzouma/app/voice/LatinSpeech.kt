package com.manzouma.app.voice

/**
 * A Latin word inside an Arabic sentence, said instead of dropped.
 *
 * Until now `VoiceText.arabicOnly` threw away every word with no Arabic letter, so an English
 * term in his sentence simply disappeared from the voice: «نورا بصوت lv_female» came out as
 * «نورا بصوت». The words the app itself uses are the worst case, because they are the ones she
 * has to be able to say.
 *
 * Two steps, in this order:
 *  1. A table of the words that must be right: the app's own vocabulary, the voice names, and the
 *     English words that turn up in his sentences. A table entry is a decision, not a guess.
 *  2. Anything else is transliterated letter by letter into Arabic letters, so an unknown word is
 *     still heard as something close instead of vanishing. The diacritizer then reads the result
 *     like any other Arabic word.
 */
internal object LatinSpeech {

    /** Words that must come out right, not approximately. */
    private val TERMS = mapOf(
        // The app and its parts.
        "nora" to "نورا",
        "voice" to "فويس",
        "chat" to "شات",
        "app" to "آب",
        "code" to "كود",
        "file" to "فايل",
        "link" to "لينك",
        "online" to "أونلاين",
        "offline" to "أوفلاين",
        "wifi" to "واي فاي",
        "ok" to "أوكي",
        "okay" to "أوكي",
        // The nine voices, as they are written in the picker.
        "lv_female" to "إل في فيميل",
        "lv_male" to "إل في ميل",
        "kore" to "كوري",
        "leda" to "ليدا",
        "aoede" to "أويد",
        "charon" to "كارون",
        "puck" to "باك",
        "fenrir" to "فنرير",
        "sulafat" to "سولافات"
    )

    /** Two letters that make one Arabic sound. Longest first, so «sh» wins over «s». */
    private val DIGRAPHS = listOf(
        "sch" to "ش", "tch" to "تش", "sh" to "ش", "ch" to "تش", "th" to "ث", "kh" to "خ",
        "ph" to "ف", "gh" to "غ", "ck" to "ك", "qu" to "كو", "oo" to "و", "ee" to "ي",
        "ea" to "ي", "ou" to "او", "oi" to "وي", "ai" to "اي", "ay" to "ي", "ey" to "ي",
        "ow" to "او", "aw" to "او"
    )

    private val LETTERS = mapOf(
        'a' to "ا", 'b' to "ب", 'c' to "ك", 'd' to "د", 'e' to "ي", 'f' to "ف",
        'g' to "ج", 'h' to "ه", 'i' to "ي", 'j' to "ج", 'k' to "ك", 'l' to "ل",
        'm' to "م", 'n' to "ن", 'o' to "و", 'p' to "ب", 'q' to "ق", 'r' to "ر",
        's' to "س", 't' to "ت", 'u' to "و", 'v' to "ف", 'w' to "و", 'x' to "كس",
        'y' to "ي", 'z' to "ز"
    )

    /** A silent «e» inside a word is not a letter: «code» is كود, «test» is تست. */
    private const val SILENT = 'e'

    /** The Arabic for one Latin word: the table first, then the letters. */
    fun toArabic(word: String): String {
        val key = word.lowercase().trim().trim('_', '-', '.', ',', '"', '\'', '(', ')', '!', '?')
        if (key.isEmpty()) return ""
        TERMS[key]?.let { return it }
        // «lv_female» and «lv-female» are the same word to him.
        TERMS[key.replace('-', '_')]?.let { return it }
        return letters(key)
    }

    private fun letters(word: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < word.length) {
            val rest = word.substring(i)
            val pair = DIGRAPHS.firstOrNull { rest.startsWith(it.first) }
            if (pair != null) {
                out.append(pair.second)
                i += pair.first.length
                continue
            }
            val ch = word[i]
            val atStart = out.isEmpty()
            // «e» inside a word is silent, at the end of it too; every other letter is said.
            if (!(ch == SILENT && !atStart)) out.append(LETTERS[ch] ?: "")
            i++
        }
        return out.toString()
    }

    /**
     * The Arabic of a phrase: Arabic words kept as they are, Latin words said in Arabic letters,
     * anything else (punctuation, stray marks) left out.
     */
    fun say(phrase: String): String =
        phrase.split(" ", "\n", "\t")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { word ->
                when {
                    // An Arabic word, with any punctuation around it taken off.
                    word.any { isArabic(it) } ->
                        word.filter { isArabic(it) || it.isDigit() }.ifBlank { null }
                    word.any { it.isLetter() } -> toArabic(word).ifBlank { null }
                    else -> null
                }
            }
            .joinToString(" ")

    /**
     * A letter of the Arabic block, so a Farsi yeh or a keheh still counts as Arabic. The block
     * also holds the marks (، ؛ ؟) and the tatweel, which are not letters and are not spoken.
     */
    private fun isArabic(ch: Char): Boolean = ch.isLetter() && ch in '\u0600'..'\u06FF'
}
