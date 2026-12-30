package com.manzouma.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A Latin word in his sentence is heard, not dropped.
 *
 * The defect: `VoiceText.arabicOnly` kept only words containing an Arabic letter, so every
 * English word vanished from the voice - including the app's own voice names, which are the
 * words she most needs to be able to say.
 */
class LatinSpeechTest {

    @Test
    fun theAppsOwnWordsAreSaid() {
        assertEquals("نورا", LatinSpeech.toArabic("nora"))
        assertEquals("نورا", LatinSpeech.toArabic("Nora"))
        assertEquals("إل في فيميل", LatinSpeech.toArabic("lv_female"))
        assertEquals("إل في فيميل", LatinSpeech.toArabic("lv-female"))
        assertEquals("كوري", LatinSpeech.toArabic("Kore"))
        assertEquals("سولافات", LatinSpeech.toArabic("sulafat"))
    }

    @Test
    fun aWordHeActuallyUsesInEnglishIsSaid() {
        assertEquals("فويس", LatinSpeech.toArabic("voice"))
        assertEquals("كود", LatinSpeech.toArabic("code"))
        assertEquals("لينك", LatinSpeech.toArabic("link"))
        assertEquals("واي فاي", LatinSpeech.toArabic("wifi"))
    }

    @Test
    fun anUnknownWordIsTransliteratedNotDropped() {
        // Not in the table, so it goes letter by letter: nothing disappears.
        val said = LatinSpeech.toArabic("test")
        assertTrue("something is said for an unknown word: $said", said.isNotBlank())
        assertTrue("it uses Arabic letters: $said", said.all { it in '\u0621'..'\u064A' })
        assertEquals("تست", said)
    }

    @Test
    fun theSentenceKeepsBothHalves() {
        assertEquals(
            "نورا بصوت إل في فيميل",
            LatinSpeech.say("نورا بصوت lv_female")
        )
        // Arabic is untouched, punctuation and stray marks are not spoken.
        assertEquals("ازيك يا نورا", LatinSpeech.say("ازيك يا نورا!"))
        assertEquals("", LatinSpeech.say("!؟."))
    }

    @Test
    fun theVoicePathUsesIt() {
        // The function the voice path calls is the one that says Latin words now.
        assertEquals("كود", VoiceText.arabicOnly("code"))
        assertEquals("عايز كود", VoiceText.arabicOnly("عايز code"))
    }
}
