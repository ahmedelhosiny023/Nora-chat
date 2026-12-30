package com.manzouma.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** He switches between her voice and the chat by saying so, and nothing else changes it. */
class AnswerModeTest {

    @Test
    fun askingForChatTurnsTheVoiceOff() {
        assertFalse(AnswerMode.from("رد عليا في الشات", current = true))
        assertFalse(AnswerMode.from("خليها كتابة", current = true))
    }

    @Test
    fun askingForVoiceTurnsItOn() {
        assertTrue(AnswerMode.from("رد بصوتك", current = false))
        assertTrue(AnswerMode.from("كلمني بالصوت", current = false))
    }

    @Test
    fun anythingElseLeavesTheModeAsItWas() {
        assertTrue(AnswerMode.from("إزاي حالك النهاردة", current = true))
        assertFalse(AnswerMode.from("إزاي حالك النهاردة", current = false))
    }
}
