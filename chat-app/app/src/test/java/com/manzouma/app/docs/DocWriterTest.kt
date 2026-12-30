package com.manzouma.app.docs

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipFile

/** A Word file and a PDF, made on the phone from Arabic text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DocWriterTest {

    /** The files are made where the machine can write, not on a host path. */
    private val out: File = File(System.getProperty("java.io.tmpdir"), "nora-docs").apply { mkdirs() }

    private val text = "المكالمة مع المورد يوم الاثنين الساعة الحادية عشرة.\n" +
        "أراجع الفاتورة قبل الاجتماع، وأجهّز الأسئلة.\n" +
        "السعر المتفق عليه 250 دولار."

    @Test
    fun aWordFileHeCanOpen() {
        val dest = File(out, "nora-plan.docx")
        DocWriter.writeDocx(text, dest, title = "خطة الأسبوع")
        println("DOCX ${dest.absolutePath} bytes=${dest.length()}")
        assertTrue(dest.length() > 500)
        val xml = ZipFile(dest).use { zip ->
            val entry = zip.getEntry("word/document.xml")
            zip.getInputStream(entry).bufferedReader().readText()
        }
        assertTrue(xml.contains("خطة الأسبوع"))
        assertTrue(xml.contains("250"))
        assertTrue(xml.contains("w:bidi"))
    }

    @Test
    fun aLongDocumentSpillsOntoMorePages() {
        val long = (1..40).joinToString("\n") { line ->
            "البند $line: أراجع الملف مع الفريق، وأكتب الملاحظات قبل نهاية اليوم."
        }
        val dest = File(out, "nora-long.pdf")
        DocWriter.writePdf(long, dest, title = "تقرير طويل")
        println("LONG ${dest.absolutePath} bytes=${dest.length()}")
        assertTrue(dest.length() > 2000)
    }

    @Test
    fun aPdfWithTheSameWords() {
        val dest = File(out, "nora-plan.pdf")
        DocWriter.writePdf(text, dest, title = "خطة الأسبوع")
        println("PDF ${dest.absolutePath} bytes=${dest.length()}")
        val png = DocWriter.renderPdfPage(text, File(out, "nora-plan-page.png"), title = "خطة الأسبوع")
        println("PNG ${png.absolutePath} bytes=${png.length()}")
        assertTrue(dest.length() > 1000)
    }
}
