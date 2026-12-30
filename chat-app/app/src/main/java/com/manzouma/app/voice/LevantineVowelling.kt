package com.manzouma.app.voice

/**
 * The words we already know how to say.
 *
 * CATT vowels on the basis of formal Arabic, so it guesses on dialect words and on names:
 * "أنا" comes back "أَنَّا" and "نورا" comes back "نُورًا". Both are valid readings of the
 * unvowelled spelling and both are wrong for him. This is the list that settles those before
 * the model is asked, so the words he actually types are never left to a guess.
 *
 * It is a plain map: add a line, and the word is right from the next build. The key is the
 * word as he writes it, without marks; the value is how it is said.
 */
internal object LevantineVowelling {

    private val WORDS: Map<String, String> = mapOf(
        // Him and her.
        "أنا" to "أَنا",
        "انا" to "أَنا",
        "نورا" to "نُورا",
        "أحمد" to "أَحْمَد",
        "احمد" to "أَحْمَد",

        // Question words and the dialect's own small words.
        "شو" to "شُو",
        "شوي" to "شْوَي",
        "ليش" to "لِيش",
        "وين" to "وَيْن",
        "كيف" to "كِيف",
        "كيفك" to "كِيفَك",
        "قديش" to "قَدِّيش",
        "متى" to "إِمْتَى",
        "هيك" to "هَيْك",
        "هلق" to "هَلَّق",
        "هلا" to "هَلَا",
        "يعني" to "يَعْنِي",
        "كمان" to "كَمَان",
        "كتير" to "كْتِير",
        "منيح" to "مْنِيح",
        "بس" to "بَسّ",
        "مش" to "مِش",
        "مو" to "مُو",
        "شي" to "شِي",
        "طيب" to "طَيِّب",
        "خلص" to "خَلَص",
        "يلا" to "يَلَّا",
        "عنجد" to "عَنْجَد",
        "عم" to "عَم",
        "رح" to "رَح",

        // The verbs and pronouns that carry most sentences.
        "بدي" to "بَدِّي",
        "بدك" to "بَدَّك",
        "بده" to "بَدُّه",
        "بدها" to "بَدَّهَا",
        "بدنا" to "بَدَّنَا",
        "عندي" to "عِنْدِي",
        "عندك" to "عِنْدَك",
        "عنده" to "عِنْدُه",
        "معي" to "مَعِي",
        "معك" to "مَعَك",
        "فيني" to "فِينِي",
        "فيك" to "فِيك",
        "إلي" to "إِلِي",
        "إلك" to "إِلَك",
        "نساعدك" to "نْسَاعْدَك",
        "أخبارك" to "أَخْبَارَك",
        "جاهزة" to "جَاهْزَة",
        "ياه" to "يَاه",
        "بدك" to "بَدَّك",
        "هيدا" to "هَيْدَا",
        "هيدي" to "هَيْدِي",
        "هلأ" to "هَلَّأ"
    )

    /** How the word is said, or null when it is not one of ours. */
    fun vowelled(bare: String): String? = WORDS[bare]

    /**
     * CATT's reading of a sentence with our words put back: the words we know are ours, the
     * rest keeps the model's marks. Words are matched one for one, so a sentence the model
     * returns with a different number of words falls back to the model untouched.
     */
    fun apply(original: String, fromCatt: String): String {
        val ours = original.split(" ").filter { it.isNotBlank() }
        val theirs = fromCatt.split(" ").filter { it.isNotBlank() }
        if (ours.size != theirs.size) return fromCatt
        return ours.indices.joinToString(" ") { index ->
            val bare = ours[index].filter { it !in MARKS }
            vowelled(bare) ?: theirs[index]
        }
    }

    private val MARKS = "\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652\u0670"

    /** The words this list settles, for measuring how much of a sentence is covered. */
    fun covered(sentence: String): Pair<Int, Int> {
        val words = sentence.split(" ").filter { word -> word.any { it.isLetter() } }
        val known = words.count { word -> vowelled(word.filter { it !in MARKS }) != null }
        return known to words.size
    }
}
