package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two messages made in the same millisecond get different ids. With one id, a delete or a retry
 * lands on the wrong message - and the ids are made in a loop when one job returns several files.
 */
class MessageIdsTest {

    @Test
    fun backToBackMessagesDoNotShareAnId() {
        val ids = MessageIds()
        val made = (1..50).map { ids.next("nora-tool") }
        assertEquals("all fifty are different", 50, made.toSet().size)
    }

    @Test
    fun thePrefixIsKeptSoTheThreadReadsTheSame() {
        val ids = MessageIds()
        assertTrue(ids.next("note").startsWith("note-"))
        assertTrue(ids.next("mine").startsWith("mine-"))
    }

    @Test
    fun theTimeIsStillInTheId() {
        val ids = MessageIds()
        val id = ids.next("local")
        val stamp = id.removePrefix("local-").substringBeforeLast('-').toLong()
        assertTrue("the id carries when it was made", stamp > 1_600_000_000_000L)
    }
}
