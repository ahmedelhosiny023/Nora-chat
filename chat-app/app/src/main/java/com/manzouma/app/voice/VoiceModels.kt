package com.manzouma.app.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The files the voice needs, and they travel inside the app.
 *
 * They used to be fetched on first use, 120 MB over the phone line, with a resume and a
 * completeness check to keep a dropped download from being used as a whole file. His decision,
 * 30 Dec: the app may be large, the voice must simply be there. So the four files ship in
 * assets, and this object is the one place that knows what they are and how big each one is.
 *
 * The engine wants a file, not an asset, so each one is copied out of the bundle once into the
 * app's own folder - a local copy, no network - and the copy is checked against the exact byte
 * count. A short copy is deleted and made again, and a build whose asset is the wrong size is
 * caught by the test that reads these same numbers.
 */
object VoiceModels {

    /** What each file weighs, measured from the server on 30 Dec, and what ships in the app. */
    const val ENCODER_BYTES = 40_049_261L
    const val DECODER_BYTES = 52_699_358L
    const val MODEL_BYTES = 27_496_361L
    const val META_BYTES = 1_498L
    const val TOTAL_BYTES = ENCODER_BYTES + DECODER_BYTES + MODEL_BYTES + META_BYTES

    /** Where the four sit inside the app's assets. */
    const val ENCODER_ASSET = "voice/encoder.onnx"
    const val DECODER_ASSET = "voice/decoder.onnx"
    const val MODEL_ASSET = "voice/model.onnx"
    const val META_ASSET = "voice/model.json"

    data class Files(
        val encoder: File,
        val decoder: File,
        val model: File,
        val meta: File
    )

    fun folder(context: Context): File =
        File(context.applicationContext.filesDir, "voice").apply { mkdirs() }

    fun files(context: Context): Files {
        val folder = folder(context)
        return Files(
            encoder = File(folder, "catt-encoder.onnx"),
            decoder = File(folder, "catt-decoder.onnx"),
            model = File(folder, "voice-model.onnx"),
            meta = File(folder, "voice-model.json")
        )
    }

    /** True when every file is on the phone at exactly the length it ships at. */
    fun isReady(context: Context): Boolean = files(context).let { set ->
        wanted(set).all { (dest, _, size) -> dest.isFile && dest.length() == size }
    }

    /**
     * The four files, copied out of the bundle the first time and checked on every launch.
     * No network, no partial file: a copy that does not come out at its exact size is thrown
     * away and made again, and if it still does not, the error names which file.
     */
    suspend fun prepare(context: Context): Files = withContext(Dispatchers.IO) {
        val set = files(context)
        for ((dest, asset, size) in wanted(set)) {
            if (dest.isFile && dest.length() == size) continue
            copyFromBundle(context, asset, dest, size)
        }
        set
    }

    private fun wanted(set: Files): List<Triple<File, String, Long>> = listOf(
        Triple(set.encoder, ENCODER_ASSET, ENCODER_BYTES),
        Triple(set.decoder, DECODER_ASSET, DECODER_BYTES),
        Triple(set.model, MODEL_ASSET, MODEL_BYTES),
        Triple(set.meta, META_ASSET, META_BYTES)
    )

    /** One file out of the bundle: written under a temporary name, then renamed when whole. */
    private fun copyFromBundle(context: Context, asset: String, dest: File, size: Long) {
        val temp = File(dest.parentFile, dest.name + ".copying")
        temp.delete()
        try {
            context.assets.open(asset).use { input ->
                temp.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
            }
            if (temp.length() != size) {
                throw IOException("the bundled " + asset + " is " + temp.length() + " bytes, not " + size)
            }
            if (!temp.renameTo(dest)) {
                dest.writeBytes(temp.readBytes())
                temp.delete()
            }
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }
}
