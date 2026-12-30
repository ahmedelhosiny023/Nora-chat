package com.manzouma.app.data

import androidx.compose.runtime.mutableStateMapOf

/**
 * Who reacted to which message.
 *
 * One reaction per message for now, and it lives in memory: nothing leaves the device. The
 * shape is deliberately the one a remote store would fill — a message id to emoji map, read
 * per bubble — so wiring it to Firebase later replaces this class and nothing in the chat.
 */
class ChatReactionStore {
    private val byMessage = mutableStateMapOf<String, String>()

    fun reactionFor(messageId: String): String? = byMessage[messageId]

    /** The same emoji a second time takes it back off, like iMessage's own tap. */
    fun toggle(messageId: String, emoji: String) {
        if (byMessage[messageId] == emoji) byMessage.remove(messageId) else byMessage[messageId] = emoji
    }
}

/** The six quick reactions, in iMessage's order. */
val QuickReactions: List<String> = listOf("\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDC4D", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDE4F")
