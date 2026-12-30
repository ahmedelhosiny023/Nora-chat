package com.manzouma.app.voice

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * A sample of her voice, made on this machine by the same code the phone runs: the Kotlin
 * front end for the phonemes, the model's own ONNX graph for the audio.
 *
 * The model files live outside the app (they are downloaded on first launch), so this test
 * points at them where they were fetched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceSampleTest {

    private val model = File("/tmp/tv/onnx/model.onnx")
    private val meta = File("/tmp/tv/model.json")

    @Test
    fun aSampleOfHerVoice() {
        // Device-only: the voice model is downloaded on the phone on first launch and is not
        // on CI. The skip says so in the report instead of passing quietly.
        assumeTrue(
            "device-only: the voice model is downloaded on the phone and is not on CI (" +
                model.absolutePath + ")",
            model.isFile && meta.isFile
        )
        val tts = VocaTts.load(model, meta)
        val samples = listOf(
            "أَهْلاً أَحْمَد، أَنا نُورا." to "nora-voice-1.wav",
            "كِيفَك الْيَوْم؟ إِنْ شَاءَ اللهُ تَكُون بِخَيْر." to "nora-voice-2.wav"
        )
        for ((text, name) in samples) {
            val audio = tts.speak(text)
            val out = File(System.getProperty("java.io.tmpdir"), name)
            VocaTts.writeWav(audio, 24000, out)
            println("SAMPLE $text -> ${out.absolutePath} seconds=${audio.size / 24000.0}")
            assertTrue("the sample is too short to be speech: ${audio.size}", audio.size > 12000)
        }
    }
}
