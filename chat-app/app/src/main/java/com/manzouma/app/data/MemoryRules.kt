package com.manzouma.app.data

/**
 * When a fact may be written down.
 *
 * His rule, older than this app: nothing is saved unless he says so. The model may ask to
 * remember anything it likes; the phone writes only what he asked for. That is why this rule
 * lives here and not in the prompt: a model that decides on its own cannot overrule it.
 *
 * The defect that put it here: he asked "تعرفي تترجمي" (a question about her own ability) and
 * she answered "حفظت عندك إنك بتعرفي تترجمي" - a fact he never asked to keep, about the wrong
 * subject.
 */
object MemoryRules {

    /** The words that mean "write this down", and nothing less. */
    private val SAVE_CUES = listOf(
        "احفظي", "احفظ", "احفظيها", "احفظيه", "خزني", "سجلي عندك", "افتكري",
        "remember this", "save this", "note this"
    )

    /** True only when he asked for the fact to be kept. */
    fun askedToSave(hisMessage: String): Boolean {
        val lowered = hisMessage.lowercase()
        return SAVE_CUES.any { lowered.contains(it) }
    }

    /**
     * The facts that may be written: what he asked to keep, and nothing at all when he did not.
     * A question about her abilities ("تعرفي تترجمي") is never a fact about him.
     */
    fun accepted(hisMessage: String, offered: List<String>): List<String> {
        if (!askedToSave(hisMessage)) return emptyList()
        return offered.map { it.trim() }.filter { it.length >= 3 }
    }
}
