package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What he says, and what it means: transcribe the last note, or read words aloud. */
class VoiceAsksTest {

    @Test
    fun aRequestToTranscribeIsUnderstood() {
        assertTrue(VoiceAsks.asksForTranscription("حوّليها لنص"))
        assertTrue(VoiceAsks.asksForTranscription("حوّلها لنص"))
        assertTrue(VoiceAsks.asksForTranscription("فرّغيها"))
        assertTrue(VoiceAsks.asksForTranscription("حوّليلي المقطع ده لنص"))
        assertTrue(VoiceAsks.asksForTranscription("فرّغيلي الصوت"))
    }

    @Test
    fun ordinaryTalkIsNotARequestToTranscribe() {
        assertFalse(VoiceAsks.asksForTranscription("صباح الخير يا نورا"))
        assertFalse(VoiceAsks.asksForTranscription("شو رأيك بهالموضوع؟"))
        assertFalse(VoiceAsks.asksForTranscription("اكتبيلي نص عن الاجتماع"))
    }

    @Test
    fun theWordsToReadComeOutOfTheRequest() {
        assertEquals("الجملة دي", VoiceAsks.readAloud("اقرأيلي الجملة دي"))
        assertEquals("مرحبا فيك", VoiceAsks.readAloud("اقرأيلي: مرحبا فيك"))
    }

    @Test
    fun pointingAtAMessageReadsThatMessage() {
        assertEquals("هيدي رسالة من الفريق", VoiceAsks.readAloud("اقرأيلي ده", "هيدي رسالة من الفريق"))
        assertEquals("هيدي رسالة من الفريق", VoiceAsks.readAloud("حوّلي النص ده لصوت", "هيدي رسالة من الفريق"))
    }

    @Test
    fun talkAboutAtextIsNotAReadingRequest() {
        assertNull(VoiceAsks.readAloud("شو مكتوب بهالنص؟"))
        assertNull(VoiceAsks.readAloud("صباح الخير"))
    }
}
