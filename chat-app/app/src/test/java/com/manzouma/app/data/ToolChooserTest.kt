package com.manzouma.app.data

import com.manzouma.app.chat.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Only the tools a message could need travel with it - and the one it needs is never dropped.
 *
 * The measurement behind it: 172 descriptions made the request 22.8 KB and the same question
 * answered 2-3 seconds slower with ten of them.
 */
class ToolChooserTest {

    private fun spec(id: String, about: String = "أداة") = ToolSpec(
        id = id,
        title = id,
        about = about,
        kind = ToolKind.API,
        target = "https://example.test/" + id
    )

    private val registry = listOf(
        spec("memory_save", "تحفظ حاجة في الذاكرة"),
        spec("reminder_set", "تضبط تذكير بوقت"),
        spec("image_make", "تولّد صورة من وصف"),
        spec("youtube_upload", "ترفع فيديو على يوتيوب"),
        spec("sheet_write", "تكتب في شيت"),
        spec("calendar_read", "تقرأ المواعيد"),
        spec("pdf_make", "تعمل ملف PDF")
    ) + (1..60).map { spec("filler_$it", "أداة إضافية رقم $it") }

    @Test
    fun theListIsCappedButNeverEmpty() {
        val chosen = ToolChooser.choose("هاي نورا", Intent.GREETING, registry)
        assertTrue("capped", chosen.size <= ToolChooser.LIMIT)
        assertTrue("never empty", chosen.isNotEmpty())
    }

    @Test
    fun theToolAMessageNeedsIsInTheList() {
        val chosen = ToolChooser.choose("عايز صورة بحر هادي", Intent.ACTION, registry).map { it.id }
        assertTrue("the image tool travels with an image request: $chosen", chosen.contains("image_make"))

        val sheet = ToolChooser.choose("اكتب في الشيت", Intent.ACTION, registry).map { it.id }
        assertTrue("the sheet tool travels with a sheet request: $sheet", sheet.contains("sheet_write"))
    }

    @Test
    fun theAlwaysNeededToolsAreAlwaysThere() {
        val chosen = ToolChooser.choose("؟؟؟؟؟", Intent.OTHER, registry).map { it.id }
        assertTrue("memory travels: $chosen", chosen.contains("memory_save"))
        assertTrue("reminders travel: $chosen", chosen.contains("reminder_set"))
    }

    @Test
    fun aSmallRegistryIsSentWhole() {
        val small = registry.take(5)
        assertEquals(small, ToolChooser.choose("أي حاجة", Intent.OTHER, small))
    }
}
