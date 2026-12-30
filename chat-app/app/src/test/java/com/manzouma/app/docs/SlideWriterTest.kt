package com.manzouma.app.docs

import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A presentation file: the parts PowerPoint reads are all there, the words are in the slides,
 * and the text is right to left. The package is checked by opening it again, not by trusting
 * the writer.
 */
class SlideWriterTest {

    private val out: File = File(System.getProperty("java.io.tmpdir"), "nora-slides").apply { mkdirs() }

    @Test
    fun aPresentationWithATitleAndTwoSections() {
        val file = File(out, "deck.pptx")
        SlideWriter.write(
            listOf(
                SlideWriter.Slide("أول جزء", listOf("المكالمة مع المورد", "السعر ٢٥٠ دولار")),
                SlideWriter.Slide("تاني جزء", listOf("المراجعة قبل الاجتماع"))
            ),
            file,
            title = "خطة الأسبوع"
        )
        assertTrue("the file is too small to be a presentation", file.length() > 1000)
        ZipFile(file).use { zip ->
            listOf(
                "[Content_Types].xml",
                "ppt/presentation.xml",
                "ppt/slides/slide1.xml",
                "ppt/slides/slide2.xml",
                "ppt/slides/slide3.xml",
                "ppt/slideMasters/slideMaster1.xml",
                "ppt/theme/theme1.xml"
            ).forEach { part ->
                assertTrue("missing part: " + part, zip.getEntry(part) != null)
            }
            val first = zip.getInputStream(zip.getEntry("ppt/slides/slide1.xml"))
                .bufferedReader().readText()
            assertTrue(first, first.contains("خطة الأسبوع"))
            assertTrue(first, first.contains("<a:rtl/>"))
            val third = zip.getInputStream(zip.getEntry("ppt/slides/slide3.xml"))
                .bufferedReader().readText()
            assertTrue(third, third.contains("المراجعة قبل الاجتماع"))
        }
    }

    @Test
    fun theTextIsEscapedSoTheFileStaysValid() {
        val file = File(out, "escape.pptx")
        SlideWriter.write(listOf(SlideWriter.Slide("A & B", listOf("<tag>"))), file, title = "")
        ZipFile(file).use { zip ->
            val slide = zip.getInputStream(zip.getEntry("ppt/slides/slide1.xml"))
                .bufferedReader().readText()
            assertTrue(slide, slide.contains("A &amp; B"))
            assertTrue(slide, slide.contains("&lt;tag&gt;"))
        }
    }

    @Test
    fun aPresentationWithNoTitleStillHasOneSlide() {
        val file = File(out, "empty.pptx")
        SlideWriter.write(emptyList(), file, title = "")
        ZipFile(file).use { zip ->
            assertTrue(zip.getEntry("ppt/slides/slide1.xml") != null)
            assertEquals(1, zip.entries().toList().count { it.name.startsWith("ppt/slides/slide") })
        }
    }
}
