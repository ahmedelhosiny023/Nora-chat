package com.manzouma.app.voice

import com.manzouma.app.data.VoiceAsks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * What he says, read the way he meant it.
 *
 * His two messages about the voice ("محرك الصوت عندك", "محرك الصوت محتاج تصليح") were read as
 * "read this aloud" because «الصوت» contains «لصوت», and the answer he got was a voice failure
 * instead of an answer. These tests pin that shut.
 */
class VoiceAskTest {

    @Test
    fun talkingAboutTheVoiceIsNotARequestToReadAloud() {
        assertNull(VoiceAsks.readAloud("محرك الصوت عندك", "أي كلام"))
        assertNull(VoiceAsks.readAloud("محرك الصوت محتاج تصليح", "أي كلام"))
        assertNull(VoiceAsks.readAloud("عايز اسمع الصوت", "أي كلام"))
        assertNull(VoiceAsks.readAloud("الفويس بتاعك مش شغال", "أي كلام"))
    }

    @Test
    fun aRealReadAloudRequestStillWorks() {
        assertEquals("كلام سابق", VoiceAsks.readAloud("اقرأيلي النص ده", "كلام سابق"))
        assertEquals("كلام معين", VoiceAsks.readAloud("اقرأيلي كلام معين"))
        assertEquals("كلام سابق", VoiceAsks.readAloud("حوّلي النص ده لصوت", "كلام سابق"))
        assertNotNull(VoiceAsks.readAloud("read it aloud", null))
    }

    @Test
    fun aTranscriptionRequestIsStillRecognised() {
        assertTrue(VoiceAsks.asksForTranscription("فرّغيلي الصوت ده"))
        assertTrue(VoiceAsks.asksForTranscription("حوّليها لنص"))
        assertFalse(VoiceAsks.asksForTranscription("محرك الصوت عندك"))
    }

    /** His three asks, in his words, and the one that failed: «مش شات». */
    @Test
    fun askingToHearHerIsRecognisedInTheWordsHeUses() {
        assertTrue(VoiceAsks.wantsVoiceReply("عرفي نفسك بالصوت"))
        assertTrue(VoiceAsks.wantsVoiceReply("عرفي نفسك ب فویس"))
        assertTrue(VoiceAsks.wantsVoiceReply("مش شات"))
        assertTrue(VoiceAsks.wantsVoiceReply("كلمني بصوتك"))
        assertTrue(VoiceAsks.wantsVoiceReply("بالفون"))
        assertTrue(VoiceAsks.wantsVoiceReply("say it in voice"))
        // A question ABOUT the voice is not a request to hear one.
        assertFalse(VoiceAsks.wantsVoiceReply("إيه الأصوات اللي عندك؟"))
        assertFalse(VoiceAsks.wantsVoiceReply("محرك الصوت عندك شغال؟"))
    }

    @Test
    fun theVoiceFailureNamesTheCause() {
        val notFound = VoiceFailure.line(IOException("HTTP 404 Not Found")).ar
        assertTrue("the reason is named: $notFound", notFound.contains("404"))

        val noNetwork = VoiceFailure.line(IOException("Unable to resolve host")).ar
        assertTrue("the network reason is named: $noNetwork", noNetwork.contains("نت"))

        val unknown = VoiceFailure.line(RuntimeException("")).ar
        assertTrue("an unknown reason says so: $unknown", unknown.contains("مش معروف"))
    }

    /**
     * The voice files ship inside the app now. His decision, 30 Dec: the app may be large and
     * the voice must simply be there - so nothing is fetched at all, and there is no URL left
     * to be wrong. What replaced the old check is the size of what ships.
     */
    @Test
    fun theVoiceFilesShipWithTheAppAndNothingIsFetched() {
        assertEquals("voice/encoder.onnx", VoiceModels.ENCODER_ASSET)
        assertEquals("voice/decoder.onnx", VoiceModels.DECODER_ASSET)
        assertEquals("voice/model.onnx", VoiceModels.MODEL_ASSET)
        assertEquals("voice/model.json", VoiceModels.META_ASSET)
        assertTrue(
            "the four files are the 120 MB set, not a placeholder",
            VoiceModels.TOTAL_BYTES == 120_246_478L
        )
    }
}
