package com.manzouma.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Every tool the registry advertises has to land somewhere it can actually run.
 *
 * That is the whole point of this test: a tool she can name but the phone cannot act on is
 * worse than a tool that was never added.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ToolActsTest {

    private fun registry(): ToolRegistry = ToolRegistry(RuntimeEnvironment.getApplication())

    /**
     * Every tool the phone advertises either runs on the phone or runs on the machine.
     *
     * A runner tool is not a gap: the model starts it as a job and the phone watches. What
     * must never happen is a tool of the phone's own kinds that has nowhere to go.
     */
    @Test
    fun everyAdvertisedToolHasAnAct() {
        val registry = registry()
        // A tool that needs his word is not a gap: it is refused on purpose at plan time and
        // goes to the decision queue instead. The rule below is about the rest.
        val unhandled = registry.all()
            .filter { tool -> tool.needs == ToolNeeds.NOTHING }
            .filter { tool ->
                val args = JSONObject().apply {
                    tool.inputs.forEach { put(it.name, ToolRunner.sampleFor(it)) }
                }
                ToolActs.plan(registry, tool.id, args, hasFile = true) is ToolAct.Refused
            }
            .map { it.id }
        assertEquals("nothing is advertised without a way to run it", emptyList<String>(), unhandled)
    }

    @Test
    fun aPageOpensByItsName() {
        val registry = registry()
        val act = ToolActs.plan(registry, "open_memory", JSONObject())
        assertTrue(act is ToolAct.OpenPage)
        assertEquals("memory", (act as ToolAct.OpenPage).page)
        assertEquals("close", (ToolActs.plan(registry, "close_page", JSONObject()) as ToolAct.OpenPage).page)
    }

    @Test
    fun thePhonesOwnToolsKeepTheirOwnActs() {
        val registry = registry()
        assertTrue(ToolActs.plan(registry, "image_resize", JSONObject()) is ToolAct.Images)
        assertTrue(ToolActs.plan(registry, "write_pdf", JSONObject()) is ToolAct.WriteDocument)
        assertTrue(ToolActs.plan(registry, "write_docx", JSONObject()) is ToolAct.WriteDocument)

        val kept = ToolActs.plan(registry, "remember", JSONObject().put("text", "المورّد اسمه مجدي"))
        assertEquals("المورّد اسمه مجدي", (kept as ToolAct.Remember).text)
    }

    @Test
    fun aToolWithNoWordsForItAsksInsteadOfSavingNothing() {
        val registry = registry()
        assertTrue(ToolActs.plan(registry, "remember", JSONObject()) is ToolAct.Refused)
        assertTrue(ToolActs.plan(registry, "remind", JSONObject()) is ToolAct.Refused)
    }

    @Test
    fun aReminderTimeIsReadInEveryShapeAModelSendsIt() {
        // Milliseconds, the shape the app uses.
        assertEquals(1_767_000_000_000L, ToolActs.momentOf(1_767_000_000_000L))
        // Seconds, the shape a model often sends.
        assertEquals(1_767_000_000_000L, ToolActs.momentOf(1_767_000_000L))
        // A date written out.
        assertEquals(
            java.time.LocalDateTime.parse("2026-12-28T21:30")
                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
            ToolActs.momentOf("2026-12-28T21:30")
        )
        // Nonsense is null, so the app asks instead of guessing a time.
        assertEquals(null, ToolActs.momentOf("بكرة بالليل"))
        assertEquals(null, ToolActs.momentOf(null))
    }

    @Test
    fun aRunnerToolStartsWhenTheFileComesWithIt() {
        val registry = registry()
        // No file: it asks for one rather than starting an empty job.
        val without = ToolActs.plan(registry, "pdf_merge", JSONObject())
        assertTrue(without is ToolAct.Refused)
        assertTrue((without as ToolAct.Refused).said.ar.contains("الملف"))

        // With the file: a real job on the machine.
        val with = ToolActs.plan(registry, "pdf_merge", JSONObject(), hasFile = true)
        assertTrue(with is ToolAct.RunJob)
        assertEquals("pdf_merge", (with as ToolAct.RunJob).spec.target)
    }

    @Test
    fun buildingAnAppIsAJobWithItsOwnSettings() {
        val registry = registry()
        val args = JSONObject().put("source", "app.zip").put("package", "com.example.shop")
        val act = ToolActs.plan(registry, "android_build", args, hasFile = true)
        assertTrue(act is ToolAct.RunJob)
        val job = act as ToolAct.RunJob
        assertEquals("android_build", job.spec.target)
        // The file is the input, not a setting: it must not be sent twice.
        assertEquals("com.example.shop", job.params.optString("package"))
        assertTrue(!job.params.has("source"))
    }

    @Test
    fun theProjectToolsLandOnRealActs() {
        val registry = registry()
        val write = ToolActs.plan(
            registry,
            "project_write",
            JSONObject().put("path", "Main.kt").put("text", "fun main() {}")
        )
        assertEquals("Main.kt", (write as ToolAct.ProjectWrite).path)
        assertEquals("fun main() {}", write.text)

        assertTrue(ToolActs.plan(registry, "project_list", JSONObject()) is ToolAct.ProjectList)
        assertTrue(ToolActs.plan(registry, "project_zip", JSONObject()) is ToolAct.ProjectZip)
        assertEquals("a.txt", (ToolActs.plan(registry, "project_read", JSONObject().put("path", "a.txt")) as ToolAct.ProjectRead).path)

        // No path named: it asks which file, instead of writing somewhere by guess.
        assertTrue(ToolActs.plan(registry, "project_write", JSONObject()) is ToolAct.Refused)
    }

    /** The 16 tools that were advertised but shadowed by ToolCalls.handles(). */
    @Test
    fun formerlyDeadToolsReachRealHandlers() {
        val registry = registry()
        val screenActions = listOf(
            "vault_ask", "vault_new", "account_setup", "youtube_upload",
            "channel_study", "image_text", "project_review"
        )
        screenActions.forEach { assertTrue(it, !ToolCalls.handles(it)) }
        val args = JSONObject()
            .put("label", "x").put("platform", "x").put("channel", "x")
            .put("title", "x").put("number", "0100").put("text", "hi")
            .put("seconds", "1").put("who", "x").put("repo", "a/b")
            .put("path", "a.txt").put("content", "x")
        val sixteen = listOf(
            "call_place", "call_say", "call_listen", "call_end", "call_state",
            "messenger_call", "vault_ask", "vault_new", "account_setup",
            "youtube_upload", "channel_study", "image_text", "project_review",
            "project_checks", "github_push", "github_repo_remove"
        )
        val refused = sixteen.filter {
            ToolActs.plan(registry, it, args, hasFile = true) is ToolAct.Refused
        }
        assertEquals("dead tools still refused", emptyList<String>(), refused)
        // Repo deletion must need his word, never run ungated.
        assertEquals(
            ToolNeeds.HIS_WORD,
            registry.all().first { it.id == "github_repo_remove" }.needs
        )
    }
}
