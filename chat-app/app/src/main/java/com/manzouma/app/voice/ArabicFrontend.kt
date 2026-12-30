package com.manzouma.app.voice

/**
 * The Arabic half of the voice's front end, in Kotlin.
 *
 * A faithful port of the model's own front end (tiny-voca's arabic_frontend.py plus the
 * Levantine layer it carries): a fully vowelled Arabic phrase goes in, one phoneme per token
 * comes out, with the stress of each word and the case endings the aligner may drop marked
 * optional. The model's graph takes exactly these tokens; nothing here guesses at them.
 *
 * The rules are kept in the same order as the original, because the order is what decides
 * the output: proclitics, then the article with its sun letters, then hamzat al-wasl, then
 * the letters, then the pausal endings. Anything that reads differently from the original
 * would be heard as a different word.
 */
internal object ArabicFrontend {

    private const val FATHA = '\u064E'
    private const val DAMMA = '\u064F'
    private const val KASRA = '\u0650'
    private const val SUKUN = '\u0652'
    private const val SHADDA = '\u0651'
    private const val FATHATAN = '\u064B'
    private const val DAMMATAN = '\u064C'
    private const val KASRATAN = '\u064D'
    private const val DAGGER = '\u0670'
    /** The 3sg suffix that becomes -o; the original uses a private character for it. */
    private const val O_SUFFIX = '\u0000'

    private val MARKS = setOf(FATHA, DAMMA, KASRA, SUKUN, SHADDA, FATHATAN, DAMMATAN, KASRATAN, DAGGER)
    private val SHORT = mapOf(FATHA to "a", DAMMA to "u", KASRA to "i")
    private val TANWEEN = mapOf(FATHATAN to "a", DAMMATAN to "u", KASRATAN to "i")

    private val CONS = mapOf(
        'ء' to "ʔ", 'أ' to "ʔ", 'إ' to "ʔ", 'ؤ' to "ʔ", 'ئ' to "ʔ", 'ب' to "b", 'ت' to "t",
        'ث' to "θ", 'ج' to "dʒ", 'ح' to "ħ", 'خ' to "x", 'د' to "d", 'ذ' to "ð", 'ر' to "r",
        'ز' to "z", 'س' to "s", 'ش' to "ʃ", 'ص' to "sˤ", 'ض' to "dˤ", 'ط' to "tˤ", 'ظ' to "ðˤ",
        'ع' to "ʕ", 'غ' to "ɣ", 'ف' to "f", 'ق' to "q", 'ك' to "k", 'ل' to "l", 'م' to "m",
        'ن' to "n", 'ه' to "h", 'و' to "w", 'ي' to "j", 'ة' to "t"
    )
    private const val SUN = "تثدذرزسشصضطظلن"
    private val EMPHATIC = setOf("sˤ", "dˤ", "tˤ", "ðˤ", "zˤ", "q", "lˤ")
    private val BACKING_BEFORE = setOf("x", "ɣ", "r")
    private val VOWELS = listOf("a", "i", "u", "aː", "iː", "uː", "ɑ", "ɑː", "eː", "oː", "e", "o")
    private val VOWEL_SET = VOWELS.toSet()
    private val LONG = setOf("aː", "iː", "uː", "ɑː", "eː", "oː")
    private val GUTTURAL_A = setOf(
        "ħ", "ʕ", "x", "ɣ", "ʔ", "h", "q", "r", "sˤ", "dˤ", "tˤ", "zˤ", "ðˤ"
    )
    private val SA_PREFIX = mapOf('و' to "w", 'ف' to "f", 'ب' to "b", 'ل' to "l", 'ك' to "k")
    private val SA_TOKEN = Regex("dʒ|sˤ|dˤ|tˤ|ðˤ|zˤ|lˤ|eː|oː|aː|iː|uː|ɑː|[abdfhijklmnqrstuwxzɡʔʕħθðʃʒɣɑeoə]")
    private val LEXICON_TOKEN = Regex("dʒ|sˤ|dˤ|tˤ|ðˤ|zˤ|lˤ|[a-zʔʕħθðʃʒɣχ]ː?")

    /** One phoneme token: which word it belongs to (-1 for a boundary), its stress, whether it may be dropped. */
    data class Phone(val p: String, val word: Int, val stress: Int = 0, val optional: Boolean = false)

    /** A letter of a word with the marks that follow it. */
    private data class Letter(val ch: Char, val marks: MutableSet<Char>)

    private fun letters(word: String): MutableList<Letter> {
        val out = mutableListOf<Letter>()
        for (ch in word) {
            if (ch in MARKS && out.isNotEmpty()) {
                out.last().marks.add(ch)
            } else if ((ch in '\u0621'..'\u064A') || ch == '\u0671') {
                out.add(Letter(ch, mutableSetOf()))
            }
        }
        return out
    }

    private fun stripMarks(s: String): String = s.filter { it !in MARKS }

    /** The Levantine pronunciation of a frequent dialect word (with one prefix), or null. */
    private fun levantineLexicon(bare: String, firstInPhrase: Boolean): List<String>? {
        fun lex(w: String, first: Boolean): List<String>? {
            val value = LEVANT_LEXICON[w] ?: return null
            var seq = SA_TOKEN.findAll(value).map { it.value }.toList()
            if (seq.firstOrNull() == "ə") {
                seq = if (first) listOf("ʔ", "e") + seq.drop(1) else seq.drop(1)
            }
            return seq
        }
        lex(bare, firstInPhrase)?.let { return it }
        val prefixes = listOf(
            "ال" to emptyList(), "بال" to listOf("b", "e"), "وال" to listOf("w", "e"),
            "فال" to listOf("f", "e"), "عال" to listOf("ʕ", "a"), "كال" to listOf("k", "e")
        )
        for ((pre, ph) in prefixes) {
            if (bare.startsWith(pre) && bare.length > pre.length + 1 && LEVANT_LEXICON.containsKey(bare.substring(pre.length))) {
                val rest = lex(bare.substring(pre.length), false) ?: continue
                val c = bare[pre.length]
                val art = if (c in SUN) listOf(CONS[c] ?: "l") else listOf("l")
                val head = ph.ifEmpty { if (firstInPhrase) listOf("ʔ", "e") else listOf("e") }
                return head + art + rest
            }
        }
        if (bare.length > 2 && SA_PREFIX.containsKey(bare[0])) {
            var rest = lex(bare.substring(1), false)
            if (rest != null) {
                if (rest.first() == "ʔ" && bare[1] in "اأإ") rest = rest.drop(1)
                val glue = if (rest[0] in listOf("a", "i", "u", "e", "o")) emptyList()
                else listOf(if (bare[0] in "وف") "a" else "e")
                return listOf(SA_PREFIX[bare[0]]!!) + glue + rest
            }
        }
        return null
    }

    /**
     * The phones of one vowelled word: a list of (phone, optional) and whether it starts with
     * hamzat al-wasl, which is what the next word needs to know.
     */
    fun wordPhones(
        word: String,
        firstInPhrase: Boolean,
        lastInPhrase: Boolean
    ): Pair<List<Pair<String, Boolean>>, Boolean> {
        // The Levantine layer has no case endings, so every word is read in its pausal form,
        // whatever its place in the phrase. The original does the same in its dialect branch.
        val pausal = true
        val bare = stripMarks(word)
        levantineLexicon(bare, firstInPhrase)?.let { seq ->
            return seq.map { it to false } to false
        }
        MSA_LEXICON[bare]?.let { value ->
            var seq = LEXICON_TOKEN.findAll(value).map { it.value }.toMutableList()
            if (bare.startsWith("ال") && !firstInPhrase) seq = seq.drop(2).toMutableList()
            val wasl = bare.startsWith("ال")
            if (!pausal && value.last() in "aiu" && seq.size > 1) {
                return seq.mapIndexed { i, s -> s to (i == seq.size - 1) } to wasl
            }
            return seq.map { it to false } to wasl
        }
        val l = letters(word)
        if (l.isEmpty()) return emptyList<Pair<String, Boolean>>() to false

        // The pronoun -ka / -ki: the case vowel moves before the k.
        if (l.size > 2 && l.last().ch == 'ك' && l.last().marks.any { it == FATHA || it == KASRA } &&
            l[l.size - 2].ch !in "اويى"
        ) {
            val v = l.last().marks.first { it == FATHA || it == KASRA }
            val previous = l[l.size - 2]
            previous.marks.removeAll(SHORT.keys + TANWEEN.keys + setOf(SUKUN))
            previous.marks.add(v)
            l.last().marks.removeAll(setOf(FATHA, KASRA))
            l.last().marks.add(SUKUN)
        }
        // A bare final k after a case damma is the same pronoun, unvowelled at a phrase end.
        if (l.size > 2 && l.last().ch == 'ك' &&
            l.last().marks.none { it in SHORT.keys || it in TANWEEN.keys || it == SUKUN || it == SHADDA } &&
            l[l.size - 2].marks.contains(DAMMA) && l[l.size - 2].ch !in "اويى"
        ) {
            l[l.size - 2].marks.remove(DAMMA)
            l[l.size - 2].marks.add(FATHA)
            l.last().marks.clear()
            l.last().marks.add(SUKUN)
        }
        // A possessive or object suffix after a case vowel: the vowel goes.
        if (l.size > 4 && l.last().ch in "اموهن") {
            val pair = l[l.size - 2].ch to l.last().ch
            if (pair in setOf('ه' to 'ا', 'ه' to 'م', 'ك' to 'م', 'ن' to 'ا', 'ه' to 'ن') &&
                l[l.size - 3].ch !in "اويى" && l[l.size - 3].marks.any { it in SHORT.keys } &&
                !l[l.size - 3].marks.contains(SUKUN)
            ) {
                l[l.size - 3].marks.removeAll(SHORT.keys)
                l[l.size - 3].marks.add(SUKUN)
            }
        }
        var fathatanN = false
        run {
            val k = if (l.last().ch in "اى" && l.size > 1) l.size - 2 else l.size - 1
            if (l[k].marks.contains(FATHATAN) && l[k].ch != 'ة') {
                l[k].marks.remove(FATHATAN)
                l[k].marks.add(SUKUN)
                fathatanN = true
                if (k == l.size - 2) l.removeAt(l.size - 1)
            }
        }
        val qAsHamza = bare !in LEVANT_Q_WORDS &&
            !(bare.isNotEmpty() && bare[0] in "وفبل" && bare.substring(1) in LEVANT_Q_WORDS)
        // 3sg masculine suffix -uhu / -ihi -> -o.
        if (l.size > 2 && l.last().ch == 'ه' && l[l.size - 2].ch !in "اويى" &&
            (l.last().marks.contains(DAMMA) || l[l.size - 2].marks.any { it == DAMMA || it == FATHA || it == KASRA }) &&
            !l[l.size - 2].marks.contains(SUKUN) && !l.last().marks.contains(SHADDA)
        ) {
            l[l.size - 2].marks.removeAll(SHORT.keys + TANWEEN.keys)
            l[l.size - 2].marks.add(SUKUN)
            l[l.size - 1] = Letter(O_SUFFIX, mutableSetOf())
        }

        val out = mutableListOf<Pair<String, Boolean>>()
        var wasl = false
        var i = 0
        var artL = false
        if (l.size > 2 && l[0].ch in "وفبك" && l[1].ch == 'ا' && l[2].ch == 'ل') {
            out.add((CONS[l[0].ch] ?: "") to false)
            val vowel = l[0].marks.firstOrNull { it in SHORT.keys }?.let { SHORT[it] }
                ?: if (l[0].ch == 'ب') "i" else "a"
            out.add(vowel to false)
            i = 1
        }
        if (i == 0 && l.size > 2 && l[0].ch == 'ل' && l[1].ch == 'ل' && !l[0].marks.contains(SUKUN)) {
            out.add("l" to false)
            out.add("i" to false)
            i = 1
            artL = true
        }
        if (!artL && i < l.size - 1 && (l[i].ch == 'ا' || l[i].ch == '\u0671') && l[i + 1].ch == 'ل') {
            val nxt = if (i + 2 < l.size) l[i + 2].ch else ' '
            if (i == 0) {
                wasl = true
                if (firstInPhrase) {
                    out.add("ʔ" to false)
                    out.add("a" to false)
                }
            }
            i += 1
            if (nxt in SUN) {
                i += 1
                if (l[i].ch != 'ل' && !l[i].marks.contains(SHADDA)) l[i].marks.add(SHADDA)
            } else {
                out.add("l" to false)
                i += 1
            }
        } else if (artL) {
            i = 1
            val nxt = if (l.size > 2) l[2].ch else ' '
            if (nxt in SUN && nxt != 'ل') {
                i = 2
                if (!l[2].marks.contains(SHADDA)) l[2].marks.add(SHADDA)
            } else {
                out.add("l" to false)
                i = 2
            }
        } else if (i == 0 && (l[0].ch == 'ا' || l[0].ch == '\u0671')) {
            wasl = true
            val v = l[0].marks.firstOrNull { it in SHORT.keys }?.let { SHORT[it] } ?: "i"
            if (firstInPhrase) {
                out.add("ʔ" to false)
                out.add(v to false)
            }
            i = 1
        }

        val n = l.size
        while (i < n) {
            val (c, m) = l[i]
            val last = i == n - 1
            val nxt = if (i + 1 < n) l[i + 1] else null
            val prevV = out.lastOrNull()?.first ?: ""
            if (c == 'ا') {
                if (prevV == "a" || prevV == "ɑ") {
                    out[out.size - 1] = "aː" to false
                } else if (last && l.size > 1 && l[i - 1].ch == 'و') {
                    // silent alif after a plural waw
                } else if (i > 0 && l[i - 1].marks.contains(FATHATAN)) {
                    // nothing: the fathatan already carries it
                } else {
                    out.add("aː" to false)
                }
                i += 1
                continue
            }
            if (c == 'آ') {
                out.add("ʔ" to false)
                out.add("aː" to false)
                i += 1
                continue
            }
            if (c == 'ى') {
                if (prevV == "a" || prevV == "ɑ" || prevV.isEmpty()) {
                    if (out.isNotEmpty()) out[out.size - 1] = "aː" to false else out.add("aː" to false)
                } else if (prevV == "i") {
                    out[out.size - 1] = "iː" to false
                } else {
                    out.add("aː" to false)
                }
                i += 1
                continue
            }
            if (c == 'و' || c == 'ي') {
                val hasVowelOrShadda = m.any { it in SHORT.keys || it in TANWEEN.keys || it == SHADDA }
                if (!hasVowelOrShadda) {
                    val long = if (c == 'و') "u" to "uː" else "i" to "iː"
                    if (prevV == long.first) {
                        out[out.size - 1] = long.second to false
                        i += 1
                        continue
                    }
                    if ((prevV == "a" || prevV == "ɑ") && m.contains(SUKUN)) {
                        // Levantine: aj -> eː, aw -> oː
                        out[out.size - 1] = (if (c == 'ي') "eː" else "oː") to false
                        i += 1
                        continue
                    }
                    if (prevV.isEmpty() || prevV in VOWEL_SET) {
                        if (!m.contains(SUKUN) && m.isEmpty() && prevV !in VOWEL_SET) {
                            out.add(long.second to false)
                            i += 1
                            continue
                        }
                    }
                }
            }
            if (c == O_SUFFIX) {
                out.add("o" to false)
                i += 1
                continue
            }
            var cons: String?
            if (c == 'ة') {
                if (pausal) {
                    if (out.isNotEmpty() && (out.last().first == "a" || out.last().first == "ɑ") &&
                        out.size > 1 && out[out.size - 2].first !in GUTTURAL_A
                    ) {
                        out[out.size - 1] = "e" to false
                    }
                    i += 1
                    continue
                }
                cons = "t"
            } else if (c == 'ق' && qAsHamza) {
                cons = "ʔ"
            } else if (c == 'ج') {
                cons = "ʒ"
            } else if (c in "ثذظ") {
                cons = when (c) {
                    'ث' -> "s"
                    'ذ' -> "z"
                    else -> "zˤ"
                }
            } else {
                cons = CONS[c]
            }
            if (cons == null) {
                i += 1
                continue
            }
            out.add(cons to false)
            if (c in "أإ" && m.none { it in SHORT.keys || it in TANWEEN.keys || it == SUKUN } &&
                nxt != null && nxt.ch !in "اوي"
            ) {
                m.add(if (c == 'إ') KASRA else FATHA)
            }
            if (m.contains(SHADDA)) out.add(cons to false)
            if (m.contains(DAGGER)) out.add("aː" to false)
            val tv = m.firstOrNull { it in TANWEEN.keys }
            val sv = m.firstOrNull { it in SHORT.keys }
            if (tv != null) {
                val v = TANWEEN[tv]!!
                if (pausal) {
                    if (v == "a" && c != 'ة') out.add("aː" to false)
                } else {
                    out.add(v to true)
                    out.add("n" to true)
                }
            } else if (sv != null) {
                val v = SHORT[sv]!!
                if (!(last && pausal)) out.add(v to last)
            }
            i += 1
        }
        if (fathatanN) {
            out.add("a" to false)
            out.add("n" to false)
        }
        return out to wasl
    }

    /** Back a / aː next to an emphatic or after a backing consonant. */
    fun emphasis(seq: List<String>): List<String> {
        val out = seq.toMutableList()
        for (k in out.indices) {
            val p = out[k]
            if (p != "a" && p != "aː") continue
            val prev = if (k > 0) out[k - 1] else ""
            val nxt = if (k + 1 < out.size) out[k + 1] else ""
            if (prev in EMPHATIC || prev in BACKING_BEFORE || nxt in EMPHATIC) {
                out[k] = if (p == "a") "ɑ" else "ɑː"
            }
        }
        return out
    }

    /** The index of the stressed vowel of one word, by syllable weight. */
    fun syllableStress(phones: List<String>): Int? {
        val vowels = phones.indices.filter { phones[it] in VOWEL_SET }
        if (vowels.isEmpty()) return null
        val syllables = mutableListOf<Pair<Int, Int>>()
        for ((j, k) in vowels.withIndex()) {
            val coda = if (j + 1 < vowels.size) vowels[j + 1] - k - 2 else phones.size - k - 1
            val weight = when {
                phones[k] !in LONG && coda <= 0 -> 1
                (if (phones[k] in LONG) 1 else 0) + coda == 1 -> 2
                else -> 3
            }
            syllables.add(k to weight)
        }
        if (syllables.size == 1) return syllables[0].first
        if (syllables.last().second == 3) return syllables.last().first
        if (syllables[syllables.size - 2].second >= 2 || syllables.size == 2) return syllables[syllables.size - 2].first
        return syllables[syllables.size - 3].first
    }

    /**
     * A vowelled phrase, in the shape the model reads: '^' at the start, ' ' between words,
     * the phones with their stress, the closing mark, '$' at the end.
     */
    fun phonemizePhrase(diacritized: String, punct: String): List<Phone> {
        val phones = mutableListOf<Phone>()
        phones.add(Phone("^", -1))
        val words = diacritized.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val perWord: MutableList<Pair<MutableList<Pair<String, Boolean>>, Boolean>> =
            words.mapIndexed { j, w ->
                val (seq, wasl) = wordPhones(w, j == 0, j == words.size - 1)
                seq.toMutableList() to wasl
            }.toMutableList()
        // Elision across words: hamzat al-wasl after a long vowel shortens it, after a
        // consonant it takes a helping vowel.
        for (j in 1 until perWord.size) {
            val (seq, wasl) = perWord[j]
            val prev = perWord[j - 1].first
            if (!wasl || prev.isEmpty()) continue
            val lastPhone = prev.last().first
            if (lastPhone in LONG) {
                val short = mapOf("aː" to "a", "iː" to "i", "uː" to "u", "ɑː" to "ɑ")[lastPhone] ?: lastPhone
                prev[prev.size - 1] = short to false
            } else if (lastPhone !in VOWEL_SET) {
                val previousWord = stripMarks(words[j - 1])
                val helper = when {
                    previousWord in setOf("هم", "أنتم", "لكم", "عليهم", "بكم", "منهم") -> "u"
                    previousWord == "من" -> "a"
                    else -> "i"
                }
                prev.add(helper to false)
            } else if (prev.last().second) {
                prev[prev.size - 1] = lastPhone to false
            }
        }
        // The name of God after an i is dark l.
        for (j in 1 until perWord.size) {
            if (stripMarks(words[j]) == "الله") {
                val prev = perWord[j - 1].first
                if (prev.isNotEmpty() && prev.last().first == "i") {
                    perWord[j] = perWord[j].first
                        .map { (if (it.first == "lˤ") "l" else it.first) to it.second }
                        .toMutableList() to perWord[j].second
                }
            }
        }
        var wordIndex = 0
        perWord.forEachIndexed { j, (seq, _) ->
            if (seq.isEmpty()) return@forEachIndexed
            val symbols = emphasis(seq.map { it.first })
            val stressAt = syllableStress(symbols)
            if (j > 0) phones.add(Phone(" ", -1))
            symbols.forEachIndexed { k, p ->
                phones.add(Phone(p, wordIndex, if (k == stressAt) 1 else 0, seq[k].second))
            }
            wordIndex += 1
        }
        if (punct.isNotEmpty()) {
            phones.add(Phone(PUNCT[punct] ?: punct, -1))
        } else {
            phones.add(Phone(" ", -1))
        }
        if (phones.last().p == " ") phones.removeAt(phones.size - 1)
        phones.add(Phone("$", -1))
        return phones
    }

    /** The punctuation the model knows, mapped from what he types. */
    private val PUNCT = mapOf(
        "،" to ",", "," to ",", "." to ".", "؟" to "?", "?" to "?", "!" to "!", "؛" to ";",
        ";" to ";", ":" to ":", "…" to "…"
    )

    /** A readable form of the tokens, for tests and for looking at what the voice will say. */
    fun show(phones: List<Phone>): String = buildString {
        for (phone in phones) {
            if (phone.word < 0) {
                when (phone.p) {
                    "^", "$" -> Unit
                    " " -> append(' ')
                    else -> append(" ").append(phone.p).append(" ")
                }
                continue
            }
            if (phone.stress == 1) append('ˈ')
            append(phone.p)
            if (phone.optional) append('?')
        }
    }.trim()
}
