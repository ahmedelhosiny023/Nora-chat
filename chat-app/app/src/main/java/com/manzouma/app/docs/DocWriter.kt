package com.manzouma.app.docs

import android.graphics.Bitmap
import java.util.zip.Deflater
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A finished document, made on the phone.
 *
 * No service, no key, no network: a .docx is a zip of XML and a .pdf is the phone's own
 * page canvas. Arabic is written right to left and shaped by the system, the way it is drawn
 * everywhere else in the app.
 */
object DocWriter {

    /** Writes the text as a Word document he can open anywhere. */
    fun writeDocx(text: String, dest: File, title: String = ""): File {
        dest.parentFile?.mkdirs()
        val body = StringBuilder()
        if (title.isNotBlank()) {
            body.append(paragraph(title, bold = true, size = 32))
        }
        for (line in bodyLines(text, title)) {
            body.append(paragraph(line, bold = false, size = 24))
        }
        val document = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134"/></w:sectPr></w:body>
</w:document>"""
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""
        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
        ZipOutputStream(FileOutputStream(dest)).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(document.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return dest
    }

    /** The lines under the title: the title itself is not said twice. */
    private fun bodyLines(text: String, title: String): List<String> {
        val lines = text.split("\n")
        val firstFilled = lines.indexOfFirst { it.isNotBlank() }
        return if (title.isNotBlank() && firstFilled >= 0 &&
            lines[firstFilled].trim() == title.trim()
        ) {
            lines.filterIndexed { index, _ -> index != firstFilled }
        } else {
            lines
        }
    }

    private fun paragraph(text: String, bold: Boolean, size: Int): String {
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val properties = "<w:pPr><w:bidi/></w:pPr>"
        val runProperties = "<w:rPr><w:rtl/>" +
            (if (bold) "<w:b/>" else "") +
            "<w:sz w:val=\"$size\"/></w:rPr>"
        return "<w:p>$properties<w:r>$runProperties<w:t xml:space=\"preserve\">$escaped</w:t></w:r></w:p>"
    }

    /**
     * Writes the text as a PDF, right to left.
     *
     * Every page is laid out by the phone's own text engine, so Arabic comes out shaped and
     * ordered the way it reads: joined letters, right edge first, numbers in their place. The
     * laid-out page is then written straight into a PDF, with no service and no font files.
     */
    /**
     * Is this really the document it claims to be?
     *
     * A PDF starts with its own signature; a DOCX is a zip that carries `word/document.xml`.
     * Both are checked here, so a file that came out empty or truncated is caught before it
     * is offered as a document.
     */
    fun verify(file: File, kind: String): Boolean {
        if (!file.isFile || file.length() < 64L) return false
        return when (kind.lowercase()) {
            "pdf" -> runCatching {
                val head = ByteArray(5)
                file.inputStream().use { it.read(head) }
                String(head, Charsets.US_ASCII) == "%PDF-"
            }.getOrDefault(false)
            "docx" -> runCatching {
                java.util.zip.ZipFile(file).use { zip -> zip.getEntry("word/document.xml") != null }
            }.getOrDefault(false)
            else -> file.length() > 0
        }
    }

    fun writePdf(text: String, dest: File, title: String = ""): File {
        dest.parentFile?.mkdirs()
        val pageImages = pages(text, title).map { renderPage(it) }
        val pdf = PdfFile(WIDTH, HEIGHT)
        for (image in pageImages) pdf.addPage(image)
        dest.writeBytes(pdf.build())
        return dest
    }

    /** The first page as an image, so the result can be looked at without a PDF reader. */
    fun renderPdfPage(text: String, dest: File, title: String = ""): File {
        dest.parentFile?.mkdirs()
        val bitmap = renderPage(pages(text, title).firstOrNull().orEmpty())
        FileOutputStream(dest).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return dest
    }

    /** One page, drawn at twice the PDF's resolution so it stays sharp when zoomed or printed. */
    private fun renderPage(lines: List<String>): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH * SCALE, HEIGHT * SCALE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.scale(SCALE.toFloat(), SCALE.toFloat())
        drawLines(lines, canvas)
        return bitmap
    }

    private fun drawLines(lines: List<String>, canvas: Canvas) {
        var y = MARGIN
        for (line in lines) {
            if (line.isNotBlank()) {
                val isTitle = line.startsWith(TITLE_MARK)
                val body = line.removePrefix(TITLE_MARK)
                val layout = StaticLayout.Builder
                    .obtain(body, 0, body.length, if (isTitle) titlePaint() else bodyPaint(), CONTENT_WIDTH)
                    .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setIncludePad(false)
                    .build()
                canvas.save()
                canvas.translate(MARGIN, y)
                layout.draw(canvas)
                canvas.restore()
            }
            y += if (line.startsWith(TITLE_MARK)) TITLE_STEP else LINE_STEP
        }
    }

    /** The whole document broken into lines, then into pages. */
    private fun pages(text: String, title: String): List<List<String>> {
        val lines = mutableListOf<String>()
        if (title.isNotBlank()) {
            lines += TITLE_MARK + title
            lines += ""
        }
        val paint = bodyPaint()
        for (raw in bodyLines(text, title)) {
            if (raw.isBlank()) {
                lines += ""
                continue
            }
            lines += wrap(raw, paint, CONTENT_WIDTH.toFloat())
        }
        val room = HEIGHT - 2 * MARGIN
        val out = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        var used = 0f
        for (line in lines) {
            val step = if (line.startsWith(TITLE_MARK)) TITLE_STEP else LINE_STEP
            if (used + step > room && current.isNotEmpty()) {
                out += current
                current = mutableListOf()
                used = 0f
            }
            current += line
            used += step
        }
        if (current.isNotEmpty()) out += current
        return if (out.isEmpty()) listOf(emptyList()) else out
    }

    /** One line of text, broken where it no longer fits the page's width. */
    private fun wrap(line: String, paint: TextPaint, width: Float): List<String> {
        val out = mutableListOf<String>()
        var current = StringBuilder()
        for (word in line.split(" ")) {
            val candidate = if (current.isEmpty()) word else current.toString() + " " + word
            if (paint.measureText(candidate) <= width) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) out.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) out.add(current.toString())
        return out
    }

    private fun bodyPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 13f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private fun titlePaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 19f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    private const val TITLE_MARK = "\u0001"
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = (WIDTH - 2 * MARGIN).toInt()
    private const val LINE_STEP = 19f
    private const val TITLE_STEP = 30f
    private const val SCALE = 3

    /**
     * A PDF holding one image per page.
     *
     * The format is written out by hand: a header, one image and one page per sheet, then the
     * table of contents the reader follows. That keeps it self-contained, with nothing to
     * download and no font to embed.
     */
    private class PdfFile(private val width: Int, private val height: Int) {

        private class Page(val jpeg: ByteArray, val width: Int, val height: Int)

        private val pages = mutableListOf<Page>()

        fun addPage(bitmap: Bitmap) {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val rgb = ByteArray(pixels.size * 3)
            var at = 0
            for (pixel in pixels) {
                rgb[at++] = (pixel shr 16 and 0xFF).toByte()
                rgb[at++] = (pixel shr 8 and 0xFF).toByte()
                rgb[at++] = (pixel and 0xFF).toByte()
            }
            val deflater = Deflater(Deflater.BEST_COMPRESSION)
            deflater.setInput(rgb)
            deflater.finish()
            val compressed = java.io.ByteArrayOutputStream(rgb.size / 4)
            val buffer = ByteArray(1 shl 16)
            while (!deflater.finished()) {
                val read = deflater.deflate(buffer)
                compressed.write(buffer, 0, read)
            }
            deflater.end()
            pages += Page(compressed.toByteArray(), bitmap.width, bitmap.height)
            bitmap.recycle()
        }

        fun build(): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val offsets = mutableListOf<Int>()
            fun write(text: String) = out.write(text.toByteArray(Charsets.ISO_8859_1))
            fun objectStart(): Int {
                offsets += out.size()
                return offsets.size
            }

            write("%PDF-1.4\n")
            out.write(byteArrayOf('%'.code.toByte(), 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), '\n'.code.toByte()))

            val pageCount = pages.size.coerceAtLeast(1)
            val firstPage = 3
            val kids = (0 until pageCount).joinToString(" ") { "${firstPage + it * 3} 0 R" }

            objectStart()
            write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

            objectStart()
            write("2 0 obj\n<< /Type /Pages /Count $pageCount /Kids [$kids] >>\nendobj\n")

            for (index in 0 until pageCount) {
                val page = pages.getOrNull(index)
                val pageObject = firstPage + index * 3
                val imageObject = pageObject + 1
                val contentObject = pageObject + 2
                val content = "q $width 0 0 $height 0 0 cm /Im0 Do Q\n".toByteArray(Charsets.ISO_8859_1)

                objectStart()
                write(
                    "$pageObject 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $width $height] " +
                        "/Resources << /XObject << /Im0 $imageObject 0 R >> >> /Contents $contentObject 0 R >>\nendobj\n"
                )

                val imageWidth = page?.width ?: width
                val imageHeight = page?.height ?: height
                val data = page?.jpeg ?: ByteArray(0)
                objectStart()
                write(
                    "$imageObject 0 obj\n<< /Type /XObject /Subtype /Image /Width $imageWidth /Height $imageHeight " +
                        "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode /Length ${data.size} >>\nstream\n"
                )
                out.write(data)
                write("\nendstream\nendobj\n")

                objectStart()
                write("$contentObject 0 obj\n<< /Length ${content.size} >>\nstream\n")
                out.write(content)
                write("endstream\nendobj\n")
            }

            val xref = out.size()
            write("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
            for (offset in offsets) write(String.format("%010d 00000 n \n", offset))
            write("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
            return out.toByteArray()
        }
    }
}
