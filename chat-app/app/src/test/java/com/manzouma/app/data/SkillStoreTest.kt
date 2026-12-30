package com.manzouma.app.data

import com.manzouma.app.chat.Skill
import com.manzouma.app.chat.Skills
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * A routine she has learned is kept on the phone, comes back after a restart, and answers the
 * message it was learned for - without the model, which is the whole point of having it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SkillStoreTest {

    private fun store() = SkillStore(RuntimeEnvironment.getApplication())

    private fun routine(name: String = "نزّل فيديو") = Skill(
        name = name,
        triggers = listOf("نزّل الفيديو", "حمّل الفيديو"),
        command = "yt-dlp",
        args = listOf("-f", "mp4")
    )

    @Test
    fun aRoutineSurvivesARestart() {
        assertNotNull(store().put(routine()))
        val reopened = SkillStore(RuntimeEnvironment.getApplication())
        val kept = reopened.all().firstOrNull { it.name == "نزّل فيديو" }
        assertNotNull("the routine is still there", kept)
        assertEquals("yt-dlp", kept!!.command)
        assertEquals(listOf("-f", "mp4"), kept.args)
        assertEquals(listOf("نزّل الفيديو", "حمّل الفيديو"), kept.triggers)
    }

    @Test
    fun aRoutineWithNoCommandOrTriggerIsRefused() {
        assertNull(store().put(Skill("بلا أمر", listOf("كلمة"), "")))
        assertNull(store().put(Skill("بلا كلمة", emptyList(), "yt-dlp")))
        assertTrue(store().all().isEmpty())
    }

    @Test
    fun theSameNameReplacesTheOldRoutine() {
        val store = store()
        store.put(routine())
        store.put(routine().copy(args = listOf("-f", "mp3")))
        assertEquals(1, store.all().count { it.name == "نزّل فيديو" })
        assertEquals(listOf("-f", "mp3"), store.all().first { it.name == "نزّل فيديو" }.args)
    }

    @Test
    fun aMessageThatMatchesRunsTheRoutine() {
        val store = store()
        store.put(routine())
        val matched = Skills.match("ممكن تنزّل الفيديو ده", store.all())
        assertNotNull("the message finds its routine", matched)
        assertEquals("yt-dlp", matched!!.command)
        assertNull("and an unrelated message does not", Skills.match("عاملة ايه النهاردة", store.all()))
    }
}
