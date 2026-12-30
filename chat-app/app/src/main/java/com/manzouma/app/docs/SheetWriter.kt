package com.manzouma.app.docs

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * A spreadsheet, written on the phone with no library at all.
 *
 * An `.xlsx` is a zip of small XML parts. Writing the four parts that Excel and Sheets both
 * accept is cheaper and more honest than pulling in a spreadsheet library for one feature: no
 * dependency to go stale, and the file can be checked by opening it again.
 *
 * Strings go in as inline strings, which every current reader understands, so there is no
 * shared-string table to get wrong.
 */
object SheetWriter {

    /** One sheet from a table of rows. The first row is written as it is, not styled. */
    fun write(rows: List<List<String>>, dest: File, sheetName: String = "Sheet1"): File {
        dest.parentFile?.mkdirs()
        ZipOutputStream(dest.outputStream().buffered()).use { zip ->
            part(zip, "[Content_Types].xml", contentTypes())
            part(zip, "_rels/.rels", rootRels())
            part(zip, "xl/workbook.xml", workbook(sheetName))
            part(zip, "xl/_rels/workbook.xml.rels", workbookRels())
            part(zip, "xl/worksheets/sheet1.xml", sheet(rows))
        }
        return dest
    }

    /**
     * Is this really a spreadsheet with the rows that were written?
     *
     * It opens the zip, checks the parts Excel needs, and looks for the last cell's text. A
     * file that is empty, truncated, or not a zip at all fails here rather than on his phone.
     */
    fun verify(file: File, expect: String? = null): Boolean {
        if (!file.isFile || file.length() < 200L) return false
        return runCatching {
            ZipFile(file).use { zip ->
                val needed = listOf(
                    "[Content_Types].xml", "xl/workbook.xml", "xl/worksheets/sheet1.xml"
                )
                if (needed.any { zip.getEntry(it) == null }) return@runCatching false
                val sheet = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))
                    .readBytes().toString(Charsets.UTF_8)
                expect == null || sheet.contains(escape(expect))
            }
        }.getOrDefault(false)
    }

    /** A table out of words: rows on lines, cells on tabs (or commas when there are no tabs). */
    fun rowsOf(text: String): List<List<String>> {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val splitter = if (lines.any { it.contains('\t') }) '\t' else ','
        return lines.map { line -> line.split(splitter).map { it.trim() } }
    }

    private fun part(zip: ZipOutputStream, name: String, body: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(body.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypes(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
        <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
        <Default Extension="xml" ContentType="application/xml"/>
        <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
        <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRels(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
        <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbook(sheetName: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
        <sheets><sheet name="${escape(sheetName)}" sheetId="1" r:id="rId1"/></sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRels(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
        <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
        </Relationships>
    """.trimIndent()

    private fun sheet(rows: List<List<String>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIndex, row ->
            append("<row r=\"").append(rowIndex + 1).append("\">")
            row.forEachIndexed { columnIndex, value ->
                val ref = columnName(columnIndex) + (rowIndex + 1)
                val numeric = value.matches(Regex("-?\\d+(\\.\\d+)?"))
                if (numeric) {
                    append("<c r=\"").append(ref).append("\"><v>").append(value).append("</v></c>")
                } else {
                    append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    append(escape(value))
                    append("</t></is></c>")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    /** A1, B1 … Z1, AA1: the column letters a spreadsheet uses. */
    fun columnName(index: Int): String {
        var left = index
        var name = ""
        while (true) {
            name = ('A' + (left % 26)) + name
            left = left / 26 - 1
            if (left < 0) break
        }
        return name
    }

    private fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
