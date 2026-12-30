package com.manzouma.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Memory that cannot be read is kept, not overwritten. The app loads its facts at start and
 * saves on the next change: without the copy, one unreadable file and the next save erases
 * everything she remembered.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemoryUnreadableTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun anUnreadableMemoryFileIsCopiedAside() {
        val app = RuntimeEnvironment.getApplication()
        val folder = File(app.filesDir, "nora").apply { mkdirs() }
        val file = File(folder, "memory.json")
        file.writeText("{ not the memory }")
        folder.listFiles().orEmpty().filter { it.name.startsWith("memory.unreadable-") }.forEach { it.delete() }

        val store = MemoryStore(app)
        assertTrue("nothing is claimed from a file that cannot be read", store.all().isEmpty())
        val copies = folder.listFiles().orEmpty().filter { it.name.startsWith("memory.unreadable-") }
        assertEquals("the file is kept beside itself", 1, copies.size)
        assertEquals("{ not the memory }", copies.first().readText())
    }
}
