package com.manzouma.app.data

/**
 * How her answer comes back in a live conversation (plan item 102): as speech, as a chat
 * message, or both. He changes it by saying so in the middle of talking — no setting to hunt
 * for — and anything he says that is not about the mode leaves it as it was.
 */
object AnswerMode {

    /** True when the answer should also be spoken. */
    fun from(heard: String, current: Boolean): Boolean {
        val lowered = heard.lowercase()
        val wantsText = listOf("شات", "كتابة", "كتابه", "بالكتابة", "chat", "text only")
            .any { lowered.contains(it) }
        val wantsVoice = listOf("صوت", "بصوتك", "كلام", "voice", "بصوت")
            .any { lowered.contains(it) }
        return when {
            wantsText -> false
            wantsVoice -> true
            else -> current
        }
    }
}
