package com.manzouma.app.data

import java.io.File

/**
 * The words inside a picture (plan item 55): he hands over a screenshot, a receipt or a page
 * someone photographed, and what comes back is the text in it.
 *
 * It runs on the phone, offline, with the recogniser Android ships: no key, no account, no
 * upload, and nothing leaves the device. The recogniser itself is plugged in from outside, so
 * the part that decides what he is told can be tested without a camera.
 */
object ImageText {

    /** What the phone's own recogniser gives back: the text it found, in reading order. */
    interface Ocr {
        suspend fun text(image: File): String
    }

    /** The recogniser's output, tidied: one line per line, empty lines gone. */
    fun clean(raw: String): String =
        raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

    /** What he reads. Never invents a word: if there is no text, it says there is none. */
    fun say(raw: String, imageName: String = ""): BiText {
        val text = clean(raw)
        if (text.isBlank()) {
            return BiText(
                "ما لقيت نص في الصورة" + (if (imageName.isBlank()) "" else " «" + imageName + "»") +
                    ". جرّب صورة أوضح أو أقرب للنص.",
                "I found no text in the picture" + (if (imageName.isBlank()) "" else " \"" + imageName + "\"") +
                    ". Try a clearer picture, closer to the text."
            )
        }
        val lines = text.lines().size
        return BiText(
            "النص اللي في الصورة" + (if (imageName.isBlank()) "" else " «" + imageName + "»") +
                " — " + lines + " سطر:\n\n" + text,
            "The text in the picture" + (if (imageName.isBlank()) "" else " \"" + imageName + "\"") +
                " — " + lines + " line(s):\n\n" + text
        )
    }

    /** The whole path: a file in, the words out. */
    suspend fun read(ocr: Ocr, image: File?): BiText {
        if (image == null || !image.isFile) {
            return BiText(
                "ابعتلي الصورة مع الطلب وأنا أقرا اللي فيها.",
                "Send me the picture with the request and I will read it."
            )
        }
        val raw = runCatching { ocr.text(image) }.getOrElse { "" }
        return say(raw, image.name)
    }
}
