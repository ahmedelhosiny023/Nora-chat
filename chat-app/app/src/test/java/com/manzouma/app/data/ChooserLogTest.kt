package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A miss is noticed, written down, and the file stays small.
 *
 * Under Robolectric because the record is written with Android's own `JSONObject`: on a plain
 * JVM that class is a stub that throws, the write is swallowed by design (a log must never break
 * a conversation), and the test would be checking an empty file.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChooserLogTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun thePhrasesOfAMissAreRecognised() {
        assertTrue(ChooserLog.looksLikeMiss("ما عندي أداة تعمل كده"))
        assertTrue(ChooserLog.looksLikeMiss("I cannot do that"))
        assertFalse(ChooserLog.looksLikeMiss("تمام، عملتها ورفعتها"))
    }

    @Test
    fun aMissIsWrittenWithWhatTravelled() {
        val folder = temp.newFolder("nora")
        ChooserLog.record(folder, "عايز أرفع فيديو", "ACTION", listOf("memory_save", "reminder_set"), "ما عندي أداة")

        val file = java.io.File(folder, "chooser-misses.jsonl")
        assertTrue("the file exists", file.isFile)
        val line = file.readLines().first()
        assertTrue(line.contains("عايز أرفع فيديو"))
        assertTrue(line.contains("memory_save"))
    }

    @Test
    fun theFileNeverGrowsPastTheCap() {
        val folder = temp.newFolder("nora2")
        repeat(ChooserLog.KEEP + 20) { index ->
            ChooserLog.record(folder, "رسالة $index", "OTHER", listOf("t"), "ما بقدر")
        }
        assertEquals(ChooserLog.KEEP, java.io.File(folder, "chooser-misses.jsonl").readLines().size)
    }
}
