package com.manzouma.app.voice

/**
 * His text, on its way to the voice.
 *
 * The model reads words, so anything written as a symbol has to become the word he would say:
 * digits become Arabic numbers, a date stays a date, a price is read out, and a percent sign
 * is "في المائة". Then the text is cut at its marks, each phrase is vowelled (the words we
 * know first, CATT for the rest), and the phrases are handed to the voice one at a time.
 *
 * A Latin word inside an Arabic sentence is said, not skipped: [LatinSpeech] turns it into
 * Arabic letters first, so «نورا بصوت lv_female» keeps the voice name instead of losing it.
 */
internal object VoiceText {

    private val ONES = listOf(
        "صفر", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة"
    )
    private val TEENS = listOf(
        "عشرة", "أحد عشر", "اثنا عشر", "ثلاثة عشر", "أربعة عشر", "خمسة عشر", "ستة عشر",
        "سبعة عشر", "ثمانية عشر", "تسعة عشر"
    )
    private val TENS = listOf(
        "", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون"
    )
    private val HUNDREDS = listOf(
        "", "مائة", "مئتان", "ثلاثمائة", "أربعمائة", "خمسمائة", "ستمائة", "سبعمائة",
        "ثمانمائة", "تسعمائة"
    )
    private val SCALES = listOf(
        Triple(1_000_000_000L, "مليار", "ملياران") to "مليارات",
        Triple(1_000_000L, "مليون", "مليونان") to "ملايين",
        Triple(1000L, "ألف", "ألفان") to "آلاف"
    )
    private const val INDIC = "٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹"
    private const val WESTERN = "01234567890123456789"

    /** The whole sentence, vowelled, ready for the voice. */
    fun vowelled(plain: String, catt: CattDiacritizer): String {
        val prepared = expandNumbers(normalize(plain))
        val out = StringBuilder()
        for ((phrase, mark) in phrases(prepared)) {
            val arabic = LatinSpeech.say(phrase)
            if (arabic.isBlank()) continue
            val fromCatt = catt.diacritize(arabic)
            out.append(LevantineVowelling.apply(arabic, fromCatt))
            if (mark.isNotEmpty()) out.append(mark)
            out.append(' ')
        }
        return out.toString().trim()
    }

    /** Digits and signs as the words he would say. */
    fun expandNumbers(text: String): String {
        val translated = buildString {
            for (ch in text) {
                val index = INDIC.indexOf(ch)
                append(if (index >= 0) WESTERN[index] else ch)
            }
        }
        val pattern = Regex("(-?)(\\d{1,3}(?:[,٬]\\d{3})+|\\d+)(?:[.٫](\\d+))?(\\s*[%٪])?")
        val expanded = pattern.replace(translated) { match ->
            val sign = match.groupValues[1]
            val whole = match.groupValues[2].replace(",", "").replace("٬", "")
            val fraction = match.groupValues[3]
            val percent = match.groupValues[4]
            var words = numberWords(whole.toLongOrNull() ?: 0L)
            if (fraction.isNotEmpty()) {
                val fractionWords = if (fraction.startsWith("0")) {
                    fraction.map { ONES[it - '0'] }.joinToString(" ")
                } else {
                    numberWords(fraction.toLongOrNull() ?: 0L)
                }
                words += " فاصلة $fractionWords"
            }
            if (sign.isNotEmpty()) words = "سالب $words"
            if (percent.isNotEmpty()) words += " في المائة"
            " $words "
        }
        return expanded.replace(Regex("[ \\t]+"), " ").trim()
    }

    fun numberWords(value: Long): String {
        if (value == 0L) return ONES[0]
        if (value >= 1_000_000_000_000L) {
            return value.toString().map { ONES[it - '0'] }.joinToString(" ")
        }
        val parts = mutableListOf<String>()
        var rest = value
        for ((scale, few) in SCALES) {
            val (size, one, two) = scale
            val count = rest / size
            rest %= size
            if (count == 0L) continue
            parts.add(
                when {
                    count == 1L -> one
                    count == 2L -> two
                    count <= 10L -> belowThousand(count) + " " + few
                    else -> belowThousand(count) + " " + one
                }
            )
        }
        if (rest > 0) parts.add(belowThousand(rest))
        return parts.joinToString(" و")
    }

    private fun belowThousand(value: Long): String {
        val parts = mutableListOf<String>()
        val hundreds = (value / 100).toInt()
        val rest = (value % 100).toInt()
        if (hundreds > 0) parts.add(HUNDREDS[hundreds])
        if (rest > 0) {
            parts.add(
                when {
                    rest < 10 -> ONES[rest]
                    rest < 20 -> TEENS[rest - 10]
                    else -> {
                        val tens = rest / 10
                        val ones = rest % 10
                        if (ones == 0) TENS[tens] else ONES[ones] + " و" + TENS[tens]
                    }
                }
            )
        }
        return parts.joinToString(" و")
    }

    /** Punctuation out, spaces single, the words he typed kept as they are. */
    fun normalize(text: String): String {
        var out = text.replace("\u0640", "")
        out = out.replace(Regex("[\"'«»“”()\\[\\]{}<>*_~`]"), " ")
        out = out.replace(Regex("\\s*-\\s*"), " ")
        return out.replace(Regex("\\s+"), " ").trim()
    }

    /** (phrase, closing mark) at the marks the voice knows. */
    fun phrases(text: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        var current = StringBuilder()
        fun flush(mark: String) {
            val phrase = current.toString().trim()
            if (phrase.isNotEmpty() && phrase.any { it.isLetterOrDigit() }) {
                out.add(phrase to mark)
            } else if (mark.isNotEmpty() && out.isNotEmpty()) {
                out[out.size - 1] = out.last().first to out.last().second.ifEmpty { mark }
            }
            current = StringBuilder()
        }
        for (ch in text) {
            if (ch in PAUSE_MARKS) flush(ch.toString()) else current.append(ch)
        }
        flush("")
        return out
    }

    /**
     * The text in pieces of at most [maxLetters] letters, cut at a space or a mark so no word is
     * split. The diacritizer runs one decoder step per letter, so a long answer is handed to it
     * a piece at a time instead of in one go.
     */
    fun chunk(text: String, maxLetters: Int): List<String> {
        val pieces = mutableListOf<String>()
        var current = StringBuilder()
        var letters = 0
        for (word in text.split(" ").filter { it.isNotBlank() }) {
            val size = word.count { it.isLetter() }
            if (letters > 0 && letters + size > maxLetters) {
                pieces.add(current.toString())
                current = StringBuilder()
                letters = 0
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)
            letters += size
        }
        if (current.isNotEmpty()) pieces.add(current.toString())
        return if (pieces.isEmpty()) listOf(text) else pieces
    }

    /**
     * The Arabic of a phrase. Arabic words pass through; a Latin word is transliterated by
     * [LatinSpeech] instead of being dropped, which is what used to lose the app's own names.
     */
    fun arabicOnly(phrase: String): String = LatinSpeech.say(phrase)

    private val PAUSE_MARKS = "،,.؟?!:;؛…"
}
