package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A page he asks for in words, and the sentences that only look like one. */
class ScreenAsksTest {

    @Test
    fun thePagesHeNamesOpen() {
        assertEquals("memory", ScreenAsks.pageIn("افتحي الذاكرة"))
        assertEquals("reminders", ScreenAsks.pageIn("وريني التذكيرات"))
        assertEquals("media", ScreenAsks.pageIn("افتحي المكتبة"))
        assertEquals("topics", ScreenAsks.pageIn("روحيني على المواضيع"))
        assertEquals("settings", ScreenAsks.pageIn("افتح الإعدادات"))
        assertEquals("memory", ScreenAsks.pageIn("open memory"))
    }

    @Test
    fun closingIsItsOwnAnswer() {
        assertEquals("close", ScreenAsks.pageIn("اقفلي"))
        assertEquals("close", ScreenAsks.pageIn("سكري الصفحة"))
    }

    @Test
    fun aSentenceAboutSomethingElseIsNotAPageRequest() {
        assertNull("a file he attached, not the library", ScreenAsks.pageIn("افتحي الملف ده"))
        assertNull(ScreenAsks.pageIn("الذاكرة عندي مش حلوة"))
        assertNull(ScreenAsks.pageIn("شو رأيك بالمواضيع الجديدة؟"))
        assertNull(ScreenAsks.pageIn(""))
    }
}
