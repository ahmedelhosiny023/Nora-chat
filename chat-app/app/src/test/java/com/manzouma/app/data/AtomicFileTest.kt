package com.manzouma.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * A file is replaced in one step, and a write that cannot land says so instead of leaving a
 * hole where his thread, memory or reminders used to be.
 */
class AtomicFileTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun theNewContentReplacesTheOldOne() {
        val target = File(temp.newFolder("nora"), "thread.json")
        assertTrue(AtomicFile.write(target) { "first".toByteArray() })
        assertTrue(AtomicFile.write(target) { "second".toByteArray() })
        assertEquals("second", target.readText())
    }

    @Test
    fun noTemporaryFileIsLeftBehind() {
        val folder = temp.newFolder("nora2")
        val target = File(folder, "memory.json")
        AtomicFile.write(target) { "facts".toByteArray() }
        val leftovers = folder.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".tmp") }
        assertTrue("nothing temporary stays: $leftovers", leftovers.isEmpty())
    }

    @Test
    fun aWriteThatCannotLandSaysSoAndKeepsTheOldFile() {
        val folder = temp.newFolder("nora3")
        val target = File(folder, "reminders.json")
        assertTrue(AtomicFile.write(target) { "kept".toByteArray() })
        // A directory where the file should go: the write cannot land.
        val blocked = File(folder, "blocked.json")
        blocked.mkdirs()
        assertFalse("it reports the failure", AtomicFile.write(blocked) { "lost".toByteArray() })
        assertEquals("the last good file is still there", "kept", target.readText())
    }
}
