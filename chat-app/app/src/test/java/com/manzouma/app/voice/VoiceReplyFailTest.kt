package com.manzouma.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What he hears when he asked for a voice and the voice did not come.
 *
 * His decision, 30 Dec, after a build answered in text with no voice note and no word about it:
 * silence after a request is the bug. One short sentence, nothing else - no reason, no error
 * text, no step names. The reason belongs in nora/voice.log, which is what VoiceFailure.line is
 * for, and that is not what goes into the chat.
 */
class VoiceReplyFailTest {

    @Test
    fun theLineIsExactlyHisSentence() {
        assertEquals("ما قدرتُ طلّع الصوت هالمرة.", VoiceFailure.NOT_THIS_TIME.ar)
        assertEquals("I could not make the voice this time.", VoiceFailure.NOT_THIS_TIME.en)
    }

    @Test
    fun itCarriesNoDiagnostics() {
        val line = VoiceFailure.NOT_THIS_TIME.ar
        assertEquals("one line only: $line", 1, line.trim().lines().size)
        assertFalse("no error code in it: $line", line.any { it.isDigit() })
        assertFalse("no colon: $line", line.contains(":"))
        assertFalse("no step name: $line", line.contains("step"))
        assertFalse("no HTTP: $line", line.contains("404"))
    }

    @Test
    fun theDiagnosticLineIsNotWhatHeSees() {
        // The log line names the cause; the chat line never does.
        val logged = VoiceFailure.line(java.io.IOException("HTTP 404 Not Found")).ar
        assertTrue("the log line names the cause", logged.contains("404"))
        assertFalse(
            "the chat line must not repeat the log: $logged",
            VoiceFailure.NOT_THIS_TIME.ar.contains("404")
        )
    }
}
