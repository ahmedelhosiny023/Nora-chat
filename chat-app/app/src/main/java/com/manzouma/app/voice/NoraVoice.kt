package com.manzouma.app.voice

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Her voice, from his words to a file he can play.
 *
 * Rewritten after the 30 Dec crash. The old version opened three ONNX sessions at app open and
 * kept all three (120 MB of weights) for the life of the screen, then allocated native buffers
 * one letter at a time while speaking. On his phone the allocation failed and the process died -
 * a native abort, which no `catch` in Kotlin can reach.
 *
 * So the rules here are the opposite of the old ones:
 *  - nothing is loaded until he asks, and nothing stays loaded after he is answered;
 *  - the diacritizer and the voice engine are opened one at a time and closed in a `finally`;
 *  - memory is checked before a model is opened, and a phone without room is refused in words
 *    that go to `nora/voice.log`, not into his chat;
 *  - every step writes `start` and then `done` to that log, so a crash names its own step on the
 *    next launch instead of leaving us guessing;
 *  - a long answer is cut into short pieces for the diacritizer, so the per-letter loop cannot
 *    run for hundreds of steps in one go;
 *  - `Throwable` is caught, not `Exception`, because `OutOfMemoryError` is an `Error`.
 */
class NoraVoice(private val context: Context, @Suppress("unused") private val scope: CoroutineScope) {

    /** The files travel inside the app; this is true when they are on the phone at full size. */
    val isReady: Boolean get() = VoiceModels.isReady(context)

    /**
     * Nothing is preloaded any more. This checks the files and the phone's memory and writes the
     * result to the log; it deliberately does not open a model, because holding one open is what
     * killed the app.
     */
    suspend fun prepare(): Unit = withContext(Dispatchers.IO) {
        VoiceModels.prepare(context)
        VoiceMemory.refuseReason(context)?.let { VoiceLog.note(context, "prepare: " + it) }
    }

    /**
     * The sentence as a voice note, written to [dest].
     *
     * One model at a time, each closed in a `finally`, with the step written down before it is
     * taken.
     */
    suspend fun speak(text: String, dest: File): File = withContext(Dispatchers.IO) {
        VoiceLog.checkPrevious(context)
        VoiceMemory.refuseReason(context)?.let { reason ->
            VoiceLog.note(context, "refused to speak: " + reason)
            throw IOException("not enough memory to speak: " + reason)
        }
        val files = VoiceModels.prepare(context)

        val vowelled = try {
            VoiceLog.step(context, "diacritize", "start")
            val catt = CattDiacritizer.load(files.encoder, files.decoder)
            val out = try {
                buildString {
                    for (piece in VoiceText.chunk(text, MAX_PIECE_LETTERS)) {
                        val one = VoiceText.vowelled(piece, catt)
                        if (one.isNotBlank()) {
                            if (isNotEmpty()) append(' ')
                            append(one)
                        }
                    }
                }
            } finally {
                catt.close()
            }
            VoiceLog.step(context, "diacritize", "done")
            out
        } catch (error: Throwable) {
            VoiceLog.note(context, "diacritize failed: " + describe(error))
            throw IOException("the words could not be vowelled: " + describe(error), error)
        }

        val audio = try {
            VoiceLog.step(context, "speak", "start")
            val engine = VocaTts.load(files.model, files.meta)
            try {
                engine.speak(vowelled)
            } finally {
                engine.close()
            }
        } catch (error: Throwable) {
            VoiceLog.note(context, "speak failed: " + describe(error))
            throw IOException("the voice engine failed while speaking: " + describe(error), error)
        }
        VoiceLog.step(context, "speak", "done")

        try {
            VoiceLog.step(context, "write", "start")
            VocaTts.writeWav(audio, 24000, dest)
            VoiceLog.step(context, "write", "done")
        } catch (error: Throwable) {
            VoiceLog.note(context, "write failed: " + describe(error))
            throw IOException("the voice note could not be written: " + describe(error), error)
        }
        dest
    }

    /** Kept for the call site at open: it now checks memory and files, and loads nothing. */
    suspend fun warmUp() {
        runCatching { prepare() }.onFailure {
            VoiceLog.note(context, "warmUp: " + describe(it))
        }
    }

    private fun describe(error: Throwable): String =
        (error.javaClass.simpleName + ": " + (error.message ?: "")).take(200)

    private companion object {
        /** Short enough that the per-letter decoder loop stays small, long enough to sound right. */
        const val MAX_PIECE_LETTERS = 40
    }
}
