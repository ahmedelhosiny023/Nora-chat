package com.manzouma.app.data

import android.content.Context
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The recogniser itself: ML Kit's on-device text recognition, wrapped so the rest of the app
 * only sees "give me the text in this file".
 *
 * It is the free one: on the phone, no key, no account, no network. Latin script is what the
 * bundled model reads; Arabic script needs the Arabic model, which is not bundled yet and is
 * named as a gap in the record rather than pretended.
 */
class PhoneOcr(context: Context) : ImageText.Ocr {

    private val app = context.applicationContext

    override suspend fun text(image: File): String = suspendCancellableCoroutine { cont ->
        val input = runCatching { InputImage.fromFilePath(app, android.net.Uri.fromFile(image)) }
            .getOrElse {
                cont.resume("")
                return@suspendCancellableCoroutine
            }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(input)
            .addOnSuccessListener { result ->
                recognizer.close()
                if (cont.isActive) cont.resume(result.text)
            }
            .addOnFailureListener {
                recognizer.close()
                if (cont.isActive) cont.resume("")
            }
        cont.invokeOnCancellation { runCatching { recognizer.close() } }
    }
}
