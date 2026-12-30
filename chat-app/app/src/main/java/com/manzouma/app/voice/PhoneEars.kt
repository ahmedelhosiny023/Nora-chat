package com.manzouma.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * The phone's own ears: Android's speech recogniser, wrapped so the live loop only sees
 * "start listening" and "stop".
 *
 * It listens in his language, keeps listening between turns (a fresh listen after every result,
 * because the platform recogniser stops itself after each phrase), and hands back the best
 * sentence it heard. Nothing is recorded to a file and nothing is uploaded by this class: the
 * recogniser runs on the device.
 *
 * If the phone has no recogniser at all, [available] says so and the loop is not started — the
 * app says that in words instead of opening a microphone that hears nothing.
 */
class PhoneEars(private val context: Context) : LiveTalk.Ears {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var onHeard: ((String) -> Unit)? = null

    @Volatile
    private var stopped = true

    override fun start(onHeard: (String) -> Unit) {
        this.onHeard = onHeard
        stopped = false
        main.post {
            if (recognizer == null) recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(listener)
            listenOnce()
        }
    }

    override fun stop() {
        stopped = true
        onHeard = null
        main.post {
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }

    private fun listenOnce() {
        if (stopped) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("ar").toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { recognizer?.startListening(intent) }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) = Unit

        override fun onResults(results: Bundle?) {
            val said = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (said.isNotBlank()) onHeard?.invoke(said)
            listenOnce()
        }

        override fun onError(error: Int) {
            // Silence and a missed phrase are not failures: the loop just listens again.
            if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            ) {
                listenOnce()
                return
            }
            // A real failure (no microphone permission, recogniser busy) ends the turn quietly;
            // the loop stays where it is and the page says nothing false about hearing him.
            stopped = true
        }
    }

    companion object {
        /** Whether this phone can hear at all. */
        fun available(context: Context): Boolean =
            runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    }
}
