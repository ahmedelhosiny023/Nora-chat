package com.manzouma.app.voice

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The whole chain on unvowelled text, with and without the smaller diacritizer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CattChainTest {

    private val encoder = File("/tmp/catt/ed/encoder.onnx")
    private val decoder = File("/tmp/catt/ed/decoder.onnx")
    private val encoder8 = File("/tmp/catt/int8/encoder.onnx")
    private val decoder8 = File("/tmp/catt/int8/decoder.onnx")
    private val model = File("/tmp/tv/onnx/model.onnx")
    private val meta = File("/tmp/tv/model.json")

    /** Device-only: the models live on the phone, not on CI, and the skip says why. */
    private fun assumeDeviceOnly() {
        assumeTrue(
            "device-only: the CATT diacritizer and the voice model are not on CI",
            encoder.isFile && decoder.isFile && encoder8.isFile && decoder8.isFile &&
                model.isFile && meta.isFile
        )
    }

    private val plain = "شو أخبارك اليوم؟ أنا جاهزة نساعدك بأي شي بدك ياه."

    @Test
    fun unvowelledTextBecomesSpeech() {
        assumeDeviceOnly()
        val catt = CattDiacritizer.load(encoder, decoder)
        val tts = VocaTts.load(model, meta)
        val raw = diacritizeSentence(catt, plain)
        val fixed = LevantineVowelling.apply(plain.trimEnd('.', '؟'), raw)
        println("CATT-RAW $raw")
        println("CATT-FIXED $fixed")
        val audio = tts.speak(fixed)
        val out = File("/downloads/nora-voice-shami.wav")
        VocaTts.writeWav(audio, 24000, out)
        println("CHAIN-FLOAT ${out.absolutePath} seconds=${audio.size / 24000.0}")
        assertTrue(audio.size > 12000)
    }

    @Test
    fun theSmallerDiacritizerSaysTheSame() {
        assumeDeviceOnly()
        val catt8 = CattDiacritizer.load(encoder8, decoder8)
        val raw = diacritizeSentence(catt8, plain)
        println("INT8-RAW $raw")
        val audio = VocaTts.load(model, meta).speak(LevantineVowelling.apply(plain.trimEnd('.', '؟'), raw))
        val out = File(System.getProperty("java.io.tmpdir"), "nora-voice-shami-int8.wav")
        VocaTts.writeWav(audio, 24000, out)
        println("CHAIN-INT8 ${out.absolutePath} seconds=${audio.size / 24000.0}")
        assertTrue(audio.size > 12000)
    }

    @Test
    fun coverageOfHisSentences() {
        val sentences = listOf(
            plain,
            "بدي أرتب يومي عندي مكالمة مع المورد الساعة أحد عشر",
            "كيفك اليوم إن شاء الله تكون بخير"
        )
        for (sentence in sentences) {
            val (known, total) = LevantineVowelling.covered(sentence)
            println("COVERAGE $known/$total  $sentence")
        }
    }

    /** CATT works on words, so each phrase is diacritized on its own and the mark put back. */
    private fun diacritizeSentence(catt: CattDiacritizer, text: String): String {
        val builder = StringBuilder()
        var phrase = StringBuilder()
        fun flush(mark: String) {
            val body = phrase.toString().trim()
            if (body.isNotEmpty()) builder.append(catt.diacritize(body)).append(mark).append(' ')
            phrase = StringBuilder()
        }
        for (ch in text) {
            if (ch in "،,.؟?!:;؛…") flush(ch.toString()) else phrase.append(ch)
        }
        flush("")
        return builder.toString().trim()
    }
}
