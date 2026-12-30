package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Two facts kept in the same millisecond get different ids. The id is what a delete names, so
 * one shared id means deleting one fact deletes both.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemoryStoreIdTest {

    private fun store() = MemoryStore(RuntimeEnvironment.getApplication())

    @Test
    fun twoFactsInOneMillisecondHaveDifferentIds() {
        val store = store()
        val first = store.add("بيحب القهوة السادة", "من كلامك", at = 1_700_000_000_000L)
        val second = store.add("بيشتغل من البيت", "من كلامك", at = 1_700_000_000_000L)
        assertNotNull(first)
        assertNotNull(second)
        assertNotEquals("the ids differ", first!!.id, second!!.id)
    }

    @Test
    fun deletingOneFactLeavesTheOther() {
        val store = store()
        val first = store.add("بيحب القهوة السادة", "من كلامك", at = 1_700_000_000_001L)!!
        store.add("بيشتغل من البيت", "من كلامك", at = 1_700_000_000_001L)
        assertTrue(store.remove(first.id))
        assertEquals("only the one he named is gone", 1, store.all().size)
    }
}
