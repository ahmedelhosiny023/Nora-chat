package com.manzouma.app.data

/**
 * What one topic's context is made of: the last few messages of that topic and nothing from
 * any other. The model never sees the whole thread, so two topics cannot bleed into each
 * other, and the memory layer under all of them carries what must not be forgotten.
 *
 * The open thread (no topic) is the whole conversation, which is what the page draws; a
 * topic is its root message and the answers that joined it.
 */
object TopicContext {

    /** How many messages of a topic travel with the next one. */
    const val WINDOW: Int = 12

    fun window(all: List<ChatMessage>, topicId: String?, limit: Int = WINDOW): List<ChatMessage> {
        val inTopic = if (topicId == null) all else all.filter { it.topic == topicId }
        return inTopic.filter { !it.deletedForMe }.sortedBy { it.seq }.takeLast(limit)
    }

    /** The topics the thread holds, newest first, each with its root message. */
    fun roots(all: List<ChatMessage>): List<ChatMessage> =
        all.filter { !it.deletedForMe && it.topic == it.id }.sortedByDescending { it.seq }
}
