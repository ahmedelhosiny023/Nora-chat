package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The source of every build, kept so an update can be undone without losing his data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuildHistoryTest {

    private val app = RuntimeEnvironment.getApplication()
    private fun project() = ProjectStore(app, "hist")
    private fun history() = BuildHistory(app)

    @Test
    fun aBuildKeepsItsOwnSourceAndThePreviousOneCanBeRead() {
        val project = project()
        project.list().forEach { project.remove(it) }

        project.write("Main.kt", "version one")
        assertTrue(history().keep("hist", 1, project))

        project.write("Main.kt", "version two")
        assertTrue(history().keep("hist", 2, project))

        val previous = history().previous("hist", 3)
        assertNotNull("there is something to go back to", previous)
        assertEquals(2, previous!!.versionCode)
        assertEquals("version two", previous.files["Main.kt"])

        val first = history().read("hist", 1)
        assertEquals("version one", first!!.files["Main.kt"])
    }

    @Test
    fun goingBackPutsTheOldSourceBackAndKeepsNothingElse() {
        val project = project()
        project.list().forEach { project.remove(it) }
        project.write("Main.kt", "old")
        history().keep("hist", 1, project)
        project.write("Main.kt", "new")
        project.write("Extra.kt", "only in the new one")
        history().keep("hist", 2, project)

        val first = history().read("hist", 1)!!
        assertEquals(1, history().restore(first, project))
        assertEquals("old", project.read("Main.kt"))
        assertNull("a file the old build never had is gone", project.read("Extra.kt"))
    }

    @Test
    fun theNewestTenAreKeptAndOlderOnesAreDropped() {
        val project = project()
        project.list().forEach { project.remove(it) }
        project.write("Main.kt", "x")
        (1..12).forEach { history().keep("hist", it, project) }
        val kept = history().versions("hist")
        assertEquals(10, kept.size)
        assertTrue("the newest are the ones kept", kept.contains(12))
        assertTrue("the oldest are gone", !kept.contains(1))
    }

    @Test
    fun anEmptyProjectKeepsNothing() {
        val project = project()
        project.list().forEach { project.remove(it) }
        assertTrue(!history().keep("hist", 1, project))
        assertNull(history().read("hist", 1))
    }

    @Test
    fun cleaningKeepsTheCurrentBuildAndTheOneRollbackNeeds() {
        val project = project()
        project.list().forEach { project.remove(it) }
        project.write("Main.kt", "x")
        (1..6).forEach { history().keep("hist", it, project) }

        val cleaned = history().clean("hist", 6)

        assertEquals(listOf(5, 6), cleaned.kept)
        assertEquals(listOf(1, 2, 3, 4), cleaned.deleted)
        assertEquals("only the two that matter are left", listOf(5, 6), history().versions("hist"))
        assertNotNull("the rollback target survived", history().read("hist", 5))
        assertNull("the old ones are gone", history().read("hist", 4))
    }

    @Test
    fun cleaningWithNothingToCleanSaysSoByDeletingNothing() {
        val project = project()
        project.list().forEach { project.remove(it) }
        project.write("Main.kt", "x")
        history().keep("hist", 1, project)
        val cleaned = history().clean("hist", 1)
        assertEquals(emptyList<Int>(), cleaned.deleted)
        assertEquals(listOf(1), cleaned.kept)
    }
}
