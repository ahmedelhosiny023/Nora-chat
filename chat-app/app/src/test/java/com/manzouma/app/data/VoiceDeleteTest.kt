package com.manzouma.app.data

import com.manzouma.app.ui.ChatHost
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * A voice note is deleted like any other message, and its recording goes with it — but only
 * after the five seconds of «تراجع» have passed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceDeleteTest {

    /** A thread with one voice note in it, written plain: the test machine has no keystore. */
    private fun seedVoiceNote(): File {
        val app = RuntimeEnvironment.getApplication()
        val media = File(app.filesDir, "chat/media").apply { mkdirs() }
        val note = File(media, "note.m4a").apply { writeBytes(ByteArray(64)) }
        val now = System.currentTimeMillis()
        File(app.filesDir, "chat/thread.json").writeText(
            """
            [{"id":"v1","ar":"","en":"","nora":false,"tAr":"٩:٤٠ ص","tEn":"9:40","seq":1,
              "sentAt":$now,
              "attachment":{"kind":"VOICE","path":"${note.absolutePath}","name":"note.m4a","duration":7400}}]
            """.trimIndent()
        )
        return note
    }

    @Test
    fun theRecordingGoesWhenTheUndoStripGoes() = runTest {
        val note = seedVoiceNote()
        val host = ChatHost(this, RuntimeEnvironment.getApplication())
        val actions = host.actions(onClose = {})
        actions.onDeleteForMe("v1")
        // Still there: the five seconds are his.
        assertTrue(note.exists())
        advanceTimeBy(6_000)
        assertFalse(note.exists())
    }

    @Test
    fun undoWithinTheFiveSecondsKeepsTheRecording() = runTest {
        val note = seedVoiceNote()
        val host = ChatHost(this, RuntimeEnvironment.getApplication())
        val actions = host.actions(onClose = {})
        val message = host.slice().chatMessages.first { it.id == "v1" }
        actions.onDeleteForMe("v1")
        actions.onRestoreMessage(message)
        advanceTimeBy(6_000)
        assertTrue(note.exists())
    }
}
