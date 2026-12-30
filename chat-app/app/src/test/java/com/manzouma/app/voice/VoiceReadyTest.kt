package com.manzouma.app.voice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile

/**
 * The voice ships inside the app, and a file that is not exactly its own size is not ready.
 *
 * It used to be fetched on first use, and the check took any file at least half its expected
 * size as whole - with the expected sizes themselves wrong. On his phone that meant the voice
 * was there, was opened, and could not speak, with nothing said about why.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceReadyTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    /** A file of an exact length, made instantly: the bytes are never read, only the size is. */
    private fun exact(name: String, size: Long) {
        val file = File(VoiceModels.folder(context), name)
        RandomAccessFile(file, "rw").use { it.setLength(size) }
    }

    private fun allFour() {
        exact("catt-encoder.onnx", VoiceModels.ENCODER_BYTES)
        exact("catt-decoder.onnx", VoiceModels.DECODER_BYTES)
        exact("voice-model.onnx", VoiceModels.MODEL_BYTES)
        exact("voice-model.json", VoiceModels.META_BYTES)
    }

    @Test
    fun everyFileAtItsExactSizeIsReady() {
        allFour()
        assertTrue(VoiceModels.isReady(context))
    }

    /** The whole point: a file shorter than it ships is a copy that stopped early. */
    @Test
    fun aShortFileIsNotReady() {
        allFour()
        exact("catt-decoder.onnx", VoiceModels.DECODER_BYTES - 1)
        assertFalse(VoiceModels.isReady(context))
    }

    @Test
    fun aMissingFileIsNotReady() {
        allFour()
        File(VoiceModels.folder(context), "voice-model.onnx").delete()
        assertFalse(VoiceModels.isReady(context))
    }

    /**
     * What ships is what the numbers say. A build whose asset is a different size fails here,
     * in the gate, and never on his phone.
     */
    @Test
    fun theBundledAssetsAreExactlyTheirStatedSizes() {
        val assets = File("src/main/assets")
        val wanted = mapOf(
            VoiceModels.ENCODER_ASSET to VoiceModels.ENCODER_BYTES,
            VoiceModels.DECODER_ASSET to VoiceModels.DECODER_BYTES,
            VoiceModels.MODEL_ASSET to VoiceModels.MODEL_BYTES,
            VoiceModels.META_ASSET to VoiceModels.META_BYTES
        )
        wanted.forEach { (path, size) ->
            val file = File(assets, path)
            assertTrue("the bundled " + path + " is in the app", file.isFile)
            assertEquals("the bundled " + path + " is the size the app checks for", size, file.length())
        }
    }
}
