package com.manzouma.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * A thread that is there but cannot be read is never quietly thrown away: the page starts
 * empty, and the file itself is copied aside first, because the next save would write over it.
 */
class ChatStoreUnreadableTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun anUnreadableThreadIsKeptBesideItself() {
        val folder = temp.newFolder("nora")
        val file = File(folder, "thread.json")
        val damaged = "{ this is not the thread }"
        file.writeText(damaged)

        val store = ChatStore(folder)
        assertTrue("nothing is shown from a file that cannot be read", store.load().isEmpty())

        val copies = folder.listFiles().orEmpty().filter { it.name.startsWith("thread.unreadable-") }
        assertEquals("exactly one copy is kept", 1, copies.size)
        assertEquals("and it holds what was on disk", damaged, copies.first().readText())
        assertTrue("the original is still there too", file.isFile)
    }

    @Test
    fun anEmptyFolderIsSimplyEmpty() {
        val folder = temp.newFolder("nora2")
        assertTrue(ChatStore(folder).load().isEmpty())
        val copies = folder.listFiles().orEmpty().filter { it.name.startsWith("thread.unreadable-") }
        assertTrue("nothing to keep, so nothing is written", copies.isEmpty())
    }
}
