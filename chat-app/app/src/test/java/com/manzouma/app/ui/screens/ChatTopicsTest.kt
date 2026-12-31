package com.manzouma.app.ui.screens

import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTopicsTest {

    private fun msg(id: String, topicId: String? = null) = ChatMessage(
        id = id,
        text = BiText(id, id),
        isFromNora = false,
        timeLabel = BiText("", ""),
        topicId = topicId
    )

    @Test
    fun `the main conversation is one thread, not a topic per message`() {
        val topics = chatTopics(listOf(msg("a"), msg("b"), msg("c")), AppLanguage.AR)
        assertEquals(1, topics.size)
        assertEquals(3, topics.single().messages.size)
        assertEquals("a", topics.single().id)
    }

    @Test
    fun `an explicit topic stays its own thread`() {
        val topics = chatTopics(
            listOf(msg("a"), msg("b"), msg("x", topicId = "x"), msg("y", topicId = "x")),
            AppLanguage.AR
        )
        assertEquals(2, topics.size)
        assertEquals(setOf(2, 2), topics.map { it.messages.size }.toSet())
    }
}
