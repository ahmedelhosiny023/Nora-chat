package com.manzouma.app.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** The voice as the app uses it: files already on the phone, one call, one WAV. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoraVoiceTest {

    @Test
    fun oneSentenceBecomesAVoiceNote() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val folder = VoiceModels.folder(context)
        // Device-only: the models are on the phone, not on CI, and the skip says why.
        val sources = listOf(
            File("/tmp/catt/int8/encoder.onnx"),
            File("/tmp/catt/int8/decoder.onnx"),
            File("/tmp/tv/onnx/model.onnx"),
            File("/tmp/tv/model.json")
        )
        assumeTrue(
            "device-only: the diacritizer and the voice model are not on CI",
            sources.all { it.isFile }
        )
        File("/tmp/catt/int8/encoder.onnx").copyTo(File(folder, "catt-encoder.onnx"), overwrite = true)
        File("/tmp/catt/int8/decoder.onnx").copyTo(File(folder, "catt-decoder.onnx"), overwrite = true)
        File("/tmp/tv/onnx/model.onnx").copyTo(File(folder, "voice-model.onnx"), overwrite = true)
        File("/tmp/tv/model.json").copyTo(File(folder, "voice-model.json"), overwrite = true)
        assertTrue(VoiceModels.isReady(context))

        val voice = NoraVoice(context, CoroutineScope(Dispatchers.IO))
        val out = File(folder, "note.wav")
        voice.speak("شو أخبارك اليوم؟", out)
        println("VOICE-NOTE ${out.absolutePath} bytes=${out.length()}")
        assertTrue(out.length() > 24_000)
    }
}
