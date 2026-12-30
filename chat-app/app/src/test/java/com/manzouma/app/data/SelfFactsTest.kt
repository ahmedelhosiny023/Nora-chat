package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The numbers an answer about the app itself must use are the real ones. */
class SelfFactsTest {

    @Test
    fun theCountIsTheRealOne() {
        val facts = SelfFacts.of(toolCount = 172, voiceReady = false, memoryCount = 7, connected = emptyList())
        assertEquals("172", facts["tools_total"])
        assertEquals("false", facts["voice_ready"])
        assertEquals("7", facts["memory_facts"])
        assertEquals("none", facts["accounts_connected"])
    }

    @Test
    fun aVoiceThatCannotSpeakSaysSoInFacts() {
        val facts = SelfFacts.of(toolCount = 172, voiceReady = false, memoryCount = 0, connected = listOf("google"))
        assertTrue("the note is present when it cannot speak", (facts["voice_note"] ?: "").isNotBlank())
        assertEquals("google", facts["accounts_connected"])
    }
}
