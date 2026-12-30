package com.manzouma.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two calls in flight at once keep their own pictures. With one shared slot the second call took
 * the first one's, or found it empty - and the chat showed a picture that belonged to another
 * message, or none at all.
 */
class RenderShotsTest {

    @Test
    fun eachCallTakesOnlyItsOwnPictures() {
        val first = listOf(File("/tmp/a.png"))
        val second = listOf(File("/tmp/b.png"), File("/tmp/c.png"))
        RenderTools.record("msg-1", first)
        RenderTools.record("msg-2", second)

        assertEquals(second, RenderTools.takeShots("msg-2"))
        assertEquals(first, RenderTools.takeShots("msg-1"))
    }

    @Test
    fun aCallTakesItsPicturesOnce() {
        RenderTools.record("msg-3", listOf(File("/tmp/d.png")))
        assertEquals(1, RenderTools.takeShots("msg-3").size)
        assertTrue("the second take is empty", RenderTools.takeShots("msg-3").isEmpty())
    }

    @Test
    fun aCallWithNoPicturesTakesNothingRatherThanSomeoneElses() {
        RenderTools.record("msg-4", listOf(File("/tmp/e.png")))
        assertTrue(RenderTools.takeShots("msg-5").isEmpty())
        assertEquals(1, RenderTools.takeShots("msg-4").size)
    }
}
