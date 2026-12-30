package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A cue fires on the word he said, not on a piece of a longer word. */
class CuesTest {

    @Test
    fun aLatinCueDoesNotFireInsideAnotherWord() {
        assertFalse("password is not a Word document", Cues.mentions("my password is wrong", "word"))
        assertFalse("blinking is not a link", Cues.mentions("the screen keeps blinking", "link"))
        assertFalse(Cues.mentions("the driver crashed", "drive"))
    }

    @Test
    fun aLatinCueFiresAsItsOwnWord() {
        assertTrue(Cues.mentions("give me a word file", "word"))
        assertTrue(Cues.mentions("word", "word"))
        assertTrue(Cues.mentions("open the link, please", "link"))
        assertTrue("install it still counts", Cues.mentions("install it now", "install it"))
    }

    @Test
    fun anArabicCueFiresInsideTheWordBecauseArabicCarriesItsParticles() {
        assertTrue(Cues.mentions("كلمني بصوتك", "صوت"))
        assertTrue(Cues.mentions("هات والرابط كمان", "رابط"))
    }

    @Test
    fun publishingIsNotTriggeredByAPhraseThatOnlyStartsLikeIt() {
        // «publish it» puts a link live. It must not fire on "publish items" or "publish item".
        assertFalse(Cues.mentions("publish items to the shop", "publish it"))
        assertTrue(Cues.mentions("ok publish it now", "publish it"))
    }

    @Test
    fun theFirstRealCueIsTheOneUsed() {
        val cues = listOf("وورد", "word", "docx")
        assertEquals("word", Cues.first("send it as word", cues))
        assertNull(Cues.first("my password is wrong", cues))
    }
}
