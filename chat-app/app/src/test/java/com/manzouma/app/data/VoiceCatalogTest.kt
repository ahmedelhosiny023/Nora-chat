package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One list, nine voices, and the default he chose.
 *
 * His correction on 30 Dec: no split between an app voice and a voice-over voice, and the
 * default is the on-device model's lv_female.
 */
class VoiceCatalogTest {

    @Test
    fun theListIsNineVoicesAndTheDefaultIsTheOneHeChose() {
        val all = VoiceCatalog.all()
        assertEquals(9, all.size)
        assertEquals(VoiceCatalog.DEFAULT, all.first().id)
        assertEquals("lv_female", all.first().id)
        assertEquals(VoiceCatalog.LOCAL, all.first().engine)
    }

    @Test
    fun theSevenGeminiVoicesAreInTheSameList() {
        val cloud = VoiceCatalog.all().filter { it.engine == VoiceCatalog.CLOUD }.map { it.id }
        assertEquals(listOf("Kore", "Leda", "Aoede", "Sulafat", "Charon", "Puck", "Fenrir"), cloud)
    }

    /** Every voice says what it needs, and none of them is called a voice-over voice. */
    @Test
    fun everyVoiceSaysWhatItNeedsAndNoneIsSplitOff() {
        VoiceCatalog.all().forEach { voice ->
            assertTrue(voice.id, voice.needs.ar.isNotBlank() && voice.needs.en.isNotBlank())
            listOf(voice.needs.ar, voice.needs.en).forEach { line ->
                assertTrue("no voice-over wording: " + line, !line.contains("voice-over", true))
                assertTrue("no voice-over wording: " + line, !line.contains("التعليق الصوتي"))
            }
        }
        assertNotNull(VoiceCatalog.find("lv_male"))
        assertEquals(VoiceCatalog.CLOUD, VoiceCatalog.find("Kore")?.engine)
    }
}
