package com.manzouma.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Numbers, dates and prices, read out the way he would say them, then spoken. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceTextTest {

    private val encoder = File("/tmp/catt/int8/encoder.onnx")
    private val decoder = File("/tmp/catt/int8/decoder.onnx")
    private val model = File("/tmp/tv/onnx/model.onnx")
    private val meta = File("/tmp/tv/model.json")

    @Test
    fun numbersBecomeWords() {
        assertEquals("اثنا عشر", VoiceText.numberWords(12))
        assertEquals("مئتان وخمسون", VoiceText.numberWords(250))
        val read = VoiceText.expandNumbers("الساعة 3 والسعر 250 دولار ويوم 12 مارس")
        println("NUMBERS $read")
        assertTrue(read.contains("ثلاثة"))
        assertTrue(read.contains("مئتان"))
        assertTrue(read.contains("اثنا عشر"))
    }

    @Test
    fun aSentenceWithADateATimeAndAPrice() {
        // Device-only: the diacritizer and the voice model are not on CI.
        assumeTrue(
            "device-only: the diacritizer and the voice model are not on CI",
            encoder.isFile && decoder.isFile && model.isFile && meta.isFile
        )
        val catt = CattDiacritizer.load(encoder, decoder)
        val plain = "اجتماعي يوم 12 مارس الساعة 3، والسعر 250 دولار."
        val prepared = VoiceText.expandNumbers(VoiceText.normalize(plain))
        println("PREPARED $prepared")
        val vowelled = VoiceText.vowelled(plain, catt)
        println("VOWELLED $vowelled")
        for (word in vowelled.split(" ")) {
            println("PHONES $word -> " + ArabicFrontend.show(ArabicFrontend.phonemizePhrase(word.trimEnd('،', '.'), "")))
        }
        val tts = VocaTts.load(model, meta)
        val audio = tts.speak(vowelled)
        val out = File("/downloads/nora-voice-numbers.wav")
        VocaTts.writeWav(audio, 24000, out)
        println("NUMBERS-SAMPLE ${out.absolutePath} seconds=${audio.size / 24000.0}")
        assertTrue(audio.size > 24000)

        // The two halves on their own, so a number can be checked without a long sentence.
        val pieces = listOf(
            "السعر مئتان وخمسون دولار." to "nora-voice-price.wav",
            "الاجتماع يوم اثنا عشر مارس." to "nora-voice-date.wav"
        )
        for ((piece, name) in pieces) {
            val spoken = VoiceText.vowelled(piece, catt)
            println("PIECE $piece -> $spoken")
            val wave = tts.speak(spoken)
            VocaTts.writeWav(wave, 24000, File("/downloads/$name"))
            println("PIECE-WAV $name seconds=${wave.size / 24000.0}")
        }
    }
}
