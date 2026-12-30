package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.junit.runner.RunWith

/** The tools in language: asking what she has, and taking one away. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ToolAsksTest {

    @Test
    fun askingForTheListIsUnderstood() {
        assertTrue(ToolAsks.asksForList("شو الأدوات اللي عندك؟"))
        assertTrue(ToolAsks.asksForList("أي أدوات عندك"))
        assertFalse(ToolAsks.asksForList("صباح الخير"))
    }

    @Test
    fun theToolToRemoveComesOutOfTheSentence() {
        assertEquals("قص الخلفية", ToolAsks.removeTarget("شيلي أداة قص الخلفية"))
        assertEquals("audio_transcribe", ToolAsks.removeTarget("احذفي أداة audio_transcribe"))
        assertNull(ToolAsks.removeTarget("شو الأخبار؟"))
    }

    @Test
    fun aToolIsFoundByNameOrByWhatItDoes() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        val tools = registry.all()
        assertEquals("image_cutout", ToolAsks.find(tools, "image_cutout")?.id)
        assertEquals("image_cutout", ToolAsks.find(tools, "قص الخلفية")?.id)
        // A word that fits more than one tool removes nothing: no guessing.
        assertNull(ToolAsks.find(tools, "فيديو"))
    }

    @Test
    fun theListSaysWhereEachToolRuns() {
        val tools = listOf(
            ToolSpec("image_resize", "تصغير صورة", "بيصغّر", ToolKind.PHONE, "image_resize"),
            ToolSpec("open_memory", "افتحي الذاكرة", "بتفتح", ToolKind.SCREEN, "memory"),
            ToolSpec("pdf_merge", "ضم PDF", "بيضم", ToolKind.RUNNER, "pdf_merge"),
            ToolSpec("rates", "أسعار الصرف", "بيرجع سعر", ToolKind.API, "GET https://x.test/y")
        )
        val ar = ToolAsks.listLines(tools, AppLanguage.AR)
        assertTrue(ar.contains("على التلفون"))
        assertTrue(ar.contains("صفحات بتفتحها"))
        assertTrue(ar.contains("على المشغّل"))
        assertTrue(ar.contains("أدوات ضفتها"))
        // Every tool appears exactly once, whatever group it lands in.
        listOf("تصغير صورة", "افتحي الذاكرة", "ضم PDF", "أسعار الصرف").forEach {
            assertEquals(it, 1, Regex(Regex.escape(it)).findAll(ar).count())
        }

        val en = ToolAsks.listLines(tools, AppLanguage.EN)
        assertTrue(en.contains("On the phone"))
        assertEquals("an empty registry says so", true, ToolAsks.listLines(emptyList(), AppLanguage.AR).contains("ما عندي"))
    }
}
