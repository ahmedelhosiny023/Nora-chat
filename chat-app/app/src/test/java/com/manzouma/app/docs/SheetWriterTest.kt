package com.manzouma.app.docs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/** The spreadsheet the phone writes: the parts Excel needs, the values, and the check. */
class SheetWriterTest {

    private fun temp(name: String): File =
        File(System.getProperty("java.io.tmpdir"), name).apply { parentFile?.mkdirs() }

    @Test
    fun aTableBecomesAFileThatCarriesItsValues() {
        val rows = listOf(
            listOf("الصنف", "الكمية", "السعر"),
            listOf("زيت", "12", "45"),
            listOf("سكر", "7", "32")
        )
        val file = SheetWriter.write(rows, temp("sheet-test.xlsx"), sheetName = "الجدول")
        assertTrue("the file is a real spreadsheet", SheetWriter.verify(file, "سكر"))

        ZipFile(file).use { zip ->
            listOf(
                "[Content_Types].xml", "xl/workbook.xml",
                "xl/_rels/workbook.xml.rels", "xl/worksheets/sheet1.xml"
            ).forEach { assertTrue("$it is in the file", zip.getEntry(it) != null) }
            val sheet = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))
                .readBytes().toString(Charsets.UTF_8)
            assertTrue("numbers are numbers", sheet.contains("<v>12</v>"))
            assertTrue("words are words", sheet.contains("زيت"))
            assertTrue("the first cell is A1", sheet.contains("r=\"A1\""))
        }
    }

    @Test
    fun aBrokenFileIsNotCalledASpreadsheet() {
        val empty = temp("empty.xlsx").apply { writeBytes(ByteArray(0)) }
        assertFalse(SheetWriter.verify(empty))
        val text = temp("not.xlsx").apply { writeText("this is not a spreadsheet at all" + " ".repeat(200)) }
        assertFalse(SheetWriter.verify(text))
        val real = SheetWriter.write(listOf(listOf("a", "b")), temp("real.xlsx"))
        assertFalse("a value that is not in it fails the check", SheetWriter.verify(real, "شي مش موجود"))
    }

    @Test
    fun wordsBecomeRowsAndCells() {
        assertEquals(
            listOf(listOf("الصنف", "الكمية"), listOf("زيت", "12")),
            SheetWriter.rowsOf("الصنف\tالكمية\nزيت\t12")
        )
        assertEquals(
            listOf(listOf("a", "b"), listOf("c", "d")),
            SheetWriter.rowsOf("a,b\nc,d")
        )
        assertTrue(SheetWriter.rowsOf("   \n\n").isEmpty())
    }

    @Test
    fun columnsGoPastZ() {
        assertEquals("A", SheetWriter.columnName(0))
        assertEquals("Z", SheetWriter.columnName(25))
        assertEquals("AA", SheetWriter.columnName(26))
        assertEquals("AB", SheetWriter.columnName(27))
    }
}
