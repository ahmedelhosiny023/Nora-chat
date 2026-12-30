package com.manzouma.app.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading the text out of a picture: the recogniser is the phone's, so what is tested here is
 * what he is told — the tidying, the count of lines, and the refusal when there is nothing to
 * read. No camera, no key, no network.
 */
class ImageTextTest {

    private class FakeOcr(private val raw: String, private val boom: Boolean = false) : ImageText.Ocr {
        var calls = 0
        override suspend fun text(image: File): String {
            calls++
            if (boom) throw IllegalStateException("no recogniser")
            return raw
        }
    }

    @Test
    fun linesAreTidiedAndCounted() {
        val raw = "  اسم المنتج  \n\n  ٤٥ جنيه \n\n"
        val said = ImageText.say(raw, "receipt.png")
        assertEquals("اسم المنتج\n٤٥ جنيه", ImageText.clean(raw))
        assertTrue(said.ar.contains("اسم المنتج"))
        assertTrue(said.ar.contains("2 سطر"))
        assertTrue(said.en.contains("2 line(s)"))
        assertTrue(said.en.contains("receipt.png"))
    }

    @Test
    fun anEmptyPictureIsRefusedInWordsNotInvented() {
        val said = ImageText.say("   \n\n ")
        assertTrue(said.en.contains("I found no text"))
        assertTrue(said.ar.contains("ما لقيت نص"))
    }

    @Test
    fun noFileAsksForThePicture() = runBlocking {
        val said = ImageText.read(FakeOcr("anything"), null)
        assertTrue(said.en.contains("Send me the picture"))
    }

    @Test
    fun aMissingFileAsksForThePictureToo() = runBlocking {
        val said = ImageText.read(FakeOcr("anything"), File("/tmp/does-not-exist-nora.png"))
        assertTrue(said.en.contains("Send me the picture"))
    }

    @Test
    fun aRealFileGoesThroughTheRecogniserOnce() = runBlocking {
        val file = File.createTempFile("nora-image-text", ".png")
        try {
            file.writeBytes(byteArrayOf(1, 2, 3))
            val ocr = FakeOcr("hello from the picture")
            val said = ImageText.read(ocr, file)
            assertEquals(1, ocr.calls)
            assertTrue(said.en.contains("hello from the picture"))
            assertTrue(said.en.contains("1 line"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun aRecogniserThatFailsSaysThereIsNoTextInsteadOfCrashing() = runBlocking {
        val file = File.createTempFile("nora-image-text", ".png")
        try {
            file.writeBytes(byteArrayOf(1, 2, 3))
            val said = ImageText.read(FakeOcr("", boom = true), file)
            assertTrue(said.en.contains("I found no text"))
            assertFalse(said.en.contains("exception"))
        } finally {
            file.delete()
        }
    }
}
