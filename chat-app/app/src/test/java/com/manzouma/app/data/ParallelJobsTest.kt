package com.manzouma.app.data

import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Several jobs at once: each one is written down the moment it starts, its state moves on its
 * own, and a job with no program fails with the reason instead of sitting there forever.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParallelJobsTest {

    @Before
    fun setUp() {
        ParallelJobs.attach(RuntimeEnvironment.getApplication())
    }

    @Test
    fun threeJobsAreWrittenDownAtOnce() {
        ParallelJobs.start("أولى :: \nتانية :: \nتالتة :: ")
        val all = ParallelJobs.jobs()
        assertTrue("the three jobs are recorded: " + all.size, all.size >= 3)
        assertTrue(all.takeLast(3).all { it.state == "queued" || it.state == "failed" })
    }

    @Test
    fun aJobWithNoProgramFailsWithItsReason() {
        ParallelJobs.start("مهمة بلا برنامج :: ")
        val job = ParallelJobs.jobs().last()
        assertTrue(job.title, job.title.contains("بلا برنامج"))
        assertTrue(job.state, job.state == "failed")
        assertTrue(job.note, job.note.contains("مفيش برنامج"))
    }

    @Test
    fun theStateIsReadBackInHisWords() {
        ParallelJobs.start("مهمة الحالة :: ")
        val state = ParallelJobs.state().ar
        assertTrue(state, state.contains("مهمة الحالة"))
        assertTrue(state, state.contains("فشلت"))
    }

    @Test
    fun anEmptyListAsksForOne() {
        val said = ParallelJobs.start("   ").ar
        assertTrue(said, said.contains("مهمة واحدة"))
    }
}
