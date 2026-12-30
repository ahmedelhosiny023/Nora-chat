package com.manzouma.app.chat

/**
 * What the app already holds, searched before any answer is generated.
 *
 * His rule, in his words: on every question the app retrieves from its own records first and
 * answers from what it found; if the search finds nothing it says so and asks for the missing
 * piece. It never answers from the model's own memory.
 *
 * The enforcement lives in [NoraBrain.reply]: when a question finds nothing here, the model is
 * not called at all. This object only does the looking, and it holds no Android types, so the
 * rules below are proven by plain unit tests.
 */
object RecordLookup {

    /** One thing the app holds: a remembered fact, a line of a conversation, a note. */
    data class Record(val text: String, val source: String, val at: Long = 0L)

    /** What a question found, and the words it was searched by. */
    data class Found(val records: List<Record>, val terms: List<String>) {
        val isEmpty: Boolean get() = records.isEmpty()
    }

    /** How many records travel with one answer. More than this stops being grounding. */
    const val LIMIT = 8

    /**
     * The words a record is searched by: no diacritics, one shape for alef and ya, no
     * punctuation, lowercase. The same normalization is applied to the record and to the
     * question, so "الموعد؟" and "الموعد" are the same word.
     */
    fun normalize(text: String): String = text
        .replace(Regex("[\\u064B-\\u0652\\u0670\\u0640]"), "")
        .replace(Regex("[\\u0623\\u0625\\u0622]"), "ا")
        .replace(Regex("[\\u0649]"), "ي")
        .replace(Regex("[\\u0629]"), "ه")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .lowercase()

    /**
     * The words worth searching for. A word of one or two letters matches half the record and
     * carries nothing, and so does a question word: "امتى" alone is not what he asked about.
     */
    fun terms(question: String): List<String> = normalize(question)
        .split(' ')
        .filter { it.length >= 3 }
        .filter { it !in STOPWORDS }
        .distinct()

    /**
     * The records that carry what was asked about, best first. A record is a hit when it holds
     * at least one word of the question; the more of the question's words it holds, the higher
     * it ranks. Ties go to the newer record.
     */
    fun search(question: String, records: List<Record>, limit: Int = LIMIT): Found {
        val words = terms(question)
        if (words.isEmpty() || records.isEmpty()) return Found(emptyList(), words)
        val scored = records.mapNotNull { record ->
            val haystack = normalize(record.text)
            if (haystack.isBlank()) return@mapNotNull null
            val score = words.count { haystack.contains(it) }
            if (score == 0) null else record to score
        }
        val best = scored
            .sortedWith(compareByDescending<Pair<Record, Int>> { it.second }.thenByDescending { it.first.at })
            .take(limit)
            .map { it.first }
        return Found(best, words)
    }

    /** The instruction that travels with the found records, so the answer comes from them. */
    fun groundingNote(): String =
        "Answer only from the records below. If they do not cover the question, say that the " +
            "record does not have it; do not answer from your own knowledge."

    /** Words that carry no subject: a record that holds one of these is not a match on it. */
    private val STOPWORDS = setOf(
        // Question words and their surroundings.
        "ايه", "اي", "فين", "امتي", "امته", "مين", "كام", "ليه", "ازاي", "هل", "هو", "هي",
        "هما", "انت", "انتي", "انا", "احنا", "ده", "دي", "دول", "علي", "على", "عن", "من", "في",
        "مع", "بس", "كان", "كانت", "لو", "ولا", "او", "و", "ثم", "كل", "شي", "حاجه", "قولي",
        "قوليلي", "عايز", "عاوز", "ممكن", "بتاع", "بتاعت", "اللي", "التي", "الذي", "هنا", "هناك",
        "النهارده", "امبارح", "بكره", "دلوقتي", "قبل", "بعد", "عشان", "لان", "كمان", "تاني",
        // The same in English.
        "the", "and", "for", "you", "your", "yours", "with", "that", "this", "these", "those",
        "what", "when", "where", "who", "why", "how", "which", "was", "were", "are", "is", "am",
        "did", "does", "do", "can", "could", "should", "would", "will", "have", "has", "had",
        "tell", "give", "show", "please", "about", "from", "there", "here", "they", "them",
        "his", "her", "its", "our", "not", "but", "all", "any", "some", "one", "two", "yes"
    )
}
