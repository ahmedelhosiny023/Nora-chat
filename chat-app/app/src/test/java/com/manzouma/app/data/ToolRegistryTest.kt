package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** The tools the app knows: the runner's list, the phone's own, and adding and removing one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ToolRegistryTest {

    @Test
    fun theRegistryStartsWithTheRunnersOwnTools() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        val ids = registry.all().map { it.id }
        assertTrue(ids.contains("image_cutout"))
        assertTrue(ids.contains("audio_transcribe"))
        assertTrue(ids.contains("write_docx"))
        assertTrue(ids.contains("remind"))
    }

    @Test
    fun aToolIsAddedAndRemovedWithoutTouchingTheApp() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        val spec = ToolSpec(
            id = "site_screenshot",
            title = "صورة من صفحة",
            about = "بيفتح صفحة عامة وبياخد صورة",
            kind = ToolKind.RUNNER,
            target = "site_screenshot",
            inputs = listOf(ToolInput("url", "text"))
        )
        assertTrue(registry.put(spec))
        assertNotNull(registry.get("site_screenshot"))
        assertTrue(registry.remove("site_screenshot"))
        assertNull(registry.get("site_screenshot"))
    }

    @Test
    fun aToolIsOnlyCalledWorkingOnceItWasTested() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        val spec = ToolSpec(
            id = "site_screenshot",
            title = "صورة من صفحة",
            about = "بيفتح صفحة عامة وبياخد صورة",
            kind = ToolKind.RUNNER,
            target = "site_screenshot"
        )
        registry.put(spec)
        assertFalse(registry.get("site_screenshot")!!.tested)
        assertTrue(registry.tested("site_screenshot"))
        assertTrue(registry.get("site_screenshot")!!.tested)
    }

    @Test
    fun aScreenActionIsDescribedTheSameWayAsAnApiCall() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        registry.put(
            ToolSpec(
                id = "press_element",
                title = "اضغط عنصر",
                about = "بيضغط عنصر على الشاشة برقمه",
                kind = ToolKind.SCREEN,
                target = "press",
                inputs = listOf(ToolInput("index", "number")),
                returns = "text",
                needs = ToolNeeds.HIS_WORD
            )
        )
        val tool = registry.get("press_element")
        assertNotNull(tool)
        assertEquals(ToolKind.SCREEN, tool!!.kind)
        assertEquals(ToolNeeds.HIS_WORD, tool.needs)
    }

    @Test
    fun aPlainFileIsReadTheWayItWasWritten() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "nora").apply { mkdirs() }
        File(dir, "tools.json").writeText(
            """[{"id":"my_tool","title":"أداة","about":"بتعمل حاجة","kind":"api","target":"GET https://example.test/x","returns":"text","needs":"nothing","tested":false,"inputs":[]}]"""
        )
        val registry = ToolRegistry(app)
        // The file is what the phone knows, plus every built-in that came after it was
        // written: a tool added in the code must not stay invisible on an older phone.
        assertEquals(ToolKind.API, registry.get("my_tool")!!.kind)
        assertNotNull(registry.get("open_memory"))
        assertTrue(registry.all().size > 1)
    }

    @Test
    fun theMachinesOwnListComesInWithoutRemovingAnything() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        val before = registry.all().map { it.id }.toSet()
        val added = registry.mergeRemote(listOf("image_cutout", "brand_new_tool"))
        assertEquals(1, added)
        assertNotNull(registry.get("brand_new_tool"))
        assertTrue(registry.all().map { it.id }.toSet().containsAll(before))
        assertEquals(0, registry.mergeRemote(listOf("brand_new_tool")))
    }

    @Test
    fun whatGoesUpWithAMessageSaysWhatTheToolDoesAndTakes() {
        val registry = ToolRegistry(RuntimeEnvironment.getApplication())
        val lines = registry.forRequest()
        assertTrue(lines.any { it.startsWith("audio_transcribe") && it.contains("audio:file") })
    }
}
