package com.manzouma.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The router is new code, so the rule is the same in every test here: anything this app does not
 * understand means "run it the old way", never "fail his task".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RouterRunTest {

    @Test
    fun aJobThatRanOnTheSandboxIsReadWithItsPlaceAndTime() {
        val answer = JSONObject(
            """{"job":"j1","place":"e2b","ms":245,"ok":true,"route":"ran","result":{"stdout":"42"}}"""
        )
        val ran = RouterRun.read(answer, "j1")
        assertNotNull(ran)
        assertEquals("e2b", ran!!.place)
        assertEquals(245L, ran.ms)
        assertTrue(ran.ok)
        assertEquals("42", ran.text)
    }

    @Test
    fun aRouteThatFailedFallsBackToTheDirectPath() {
        val answer = JSONObject("""{"job":"j2","place":"","route":"failed","ok":false}""")
        assertNull(RouterRun.read(answer, "j2"))
    }

    @Test
    fun anAnswerWithoutAPlaceIsNotTrusted() {
        val answer = JSONObject("""{"job":"j3","ok":true,"route":"ran"}""")
        assertNull(RouterRun.read(answer, "j3"))
    }

    @Test
    fun aProgramThatRanAndFailedIsStillReportedNotHidden() {
        val answer = JSONObject(
            """{"job":"j4","place":"actions","ms":4300,"ok":false,"route":"ran","result":{"stderr":"boom"}}"""
        )
        val ran = RouterRun.read(answer, "j4")
        assertNotNull(ran)
        assertEquals("actions", ran!!.place)
        assertEquals(false, ran.ok)
    }
}
