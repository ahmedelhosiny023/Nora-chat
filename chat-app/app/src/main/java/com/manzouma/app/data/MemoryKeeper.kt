package com.manzouma.app.data

/**
 * «احفظي»: what he tells her to keep, taken out of the sentence.
 *
 * His words are the fact; the command is not. Only the command and the connector after it
 * are dropped, so "احفظي إن المورد اسمه مجدي" is kept as "المورد اسمه مجدي" and nothing is
 * reworded or invented.
 */
object MemoryKeeper {

    /** The words that mean "keep this", longest first so «احفظي» is not read as «احفظ». */
    private val COMMANDS = listOf(
        "متنسيش", "متنساش", "افتكري", "افتكر", "تذكري", "تذكر", "سجلي", "سجل",
        "احفظي", "احفظ", "خليكي فاكرة", "خليك فاكر", "remember"
    ).sortedByDescending { it.length }

    /** The connector that follows the command, dropped with it. */
    private val CONNECTORS = listOf(
        "إنك", "انك", "أنك", "بأن", "بإن", "إن", "ان", "أن", "اللي", "أنه", "انه"
    ).sortedByDescending { it.length }

    /** The fact in his message, or null when he did not ask her to keep anything. */
    fun factIn(text: String): String? {
        val message = text.trim()
        val command = COMMANDS.firstOrNull { message.contains(it) } ?: return null
        var rest = message.substringAfter(command).trim()
        CONNECTORS.firstOrNull { rest.startsWith(it) }?.let { rest = rest.removePrefix(it).trim() }
        rest = rest.trimStart(':', '،', '؛', '-', '.', ' ')
        return rest.takeIf { it.length >= 3 }
    }

    /** What he asked her to forget: the words to look for, or "this one". */
    data class DeleteAsk(val query: String, val thisOne: Boolean)

    private val DELETE_COMMANDS = listOf(
        "امسحي", "امسح", "احذفي", "احذف", "شيلي", "شيل", "delete", "forget"
    ).sortedByDescending { it.length }

    /** «دي»/«ده»/«هذا»: he means the one he just heard, not a search. */
    private val THIS_WORDS = listOf("دي", "ده", "هذا", "هذه", "هو", "هي", "it", "this", "that")

    /** The deletion in his message, or null when he did not ask to forget anything. */
    fun deletionIn(text: String): DeleteAsk? {
        val message = text.trim()
        val command = DELETE_COMMANDS.firstOrNull { message.contains(it) } ?: return null
        var rest = message.substringAfter(command).trim()
        CONNECTORS.firstOrNull { rest.startsWith(it) }?.let { rest = rest.removePrefix(it).trim() }
        rest = rest.trimStart(':', '،', '؛', '-', '.', ' ')
        if (rest.isEmpty() || THIS_WORDS.any { rest == it }) return DeleteAsk("", true)
        return DeleteAsk(rest, false)
    }

    /** «تم المسح»: his own answer for a deletion. */
    fun deleted(): BiText = BiText("تم المسح", "Deleted")

    /** «تم الحفظ»: his own answer for a save, not a sentence of her own. */
    fun saved(): BiText = BiText("تم الحفظ", "Saved")

    /**
     * What to say about a save, decided from what actually happened.
     *
     * «تم الحفظ» only when the fact went in, or was already there - the store answers null for
     * a fact it already had and for one too thin to keep, and telling him "saved" for either is
     * the kind of small lie that costs him trust in everything else she says.
     */
    fun savedLine(kept: Boolean, already: Boolean): BiText =
        if (kept || already) saved()
        else BiText("ما حفظتها: الكلام قصير أو مش واضح.", "I did not save it: too short or unclear.")
}
