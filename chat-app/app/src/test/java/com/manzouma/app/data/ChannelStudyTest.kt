package com.manzouma.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The study has to be right about the one number that matters: a video's multiple over the
 * channel's own median. Everything else is wording on top of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChannelStudyTest {

    private fun post(title: String, views: Long) = ChannelStudy.Post(title, views)

    @Test
    fun theMultipleIsMeasuredAgainstTheChannelsOwnMedian() {
        val posts = listOf(
            post("a", 100), post("b", 200), post("c", 300),
            post("hit", 900), post("weak", 40)
        )
        val study = ChannelStudy.study(posts)
        assertEquals(200.0, study.median, 0.001)
        assertEquals(4.5, ChannelStudy.multiple(900, study.median), 0.001)
        assertEquals(0.2, ChannelStudy.multiple(40, study.median), 0.001)
        assertTrue(study.outliers.any { it.first.title == "hit" })
        assertTrue(study.weakest.any { it.first.title == "weak" })
    }

    @Test
    fun aHitIsNotHiddenByBigNumbersElsewhere() {
        // A small channel whose one video beat its own median is what the study is for.
        val study = ChannelStudy.study(listOf(post("x", 10), post("y", 10), post("z", 10), post("win", 60)))
        assertEquals(1, study.outliers.size)
        assertEquals("win", study.outliers.single().first.title)
    }

    @Test
    fun aChannelWithNoHitsSaysSoInsteadOfInventingOne() {
        val study = ChannelStudy.study(listOf(post("a", 100), post("b", 120), post("c", 90)))
        assertTrue(study.outliers.isEmpty())
        val said = ChannelStudy.render(study)
        assertTrue(said.en.contains("needs a new subject"))
    }

    @Test
    fun longAndRepeatedTitlesAreNamed() {
        val long = "a".repeat(70)
        val study = ChannelStudy.study(listOf(post(long, 10), post("Same Title", 10), post("same title", 10)))
        assertEquals(1, study.longTitles.size)
        assertEquals(listOf("same title"), study.repeatedTitles)
    }

    @Test
    fun theRetentionExportGivesTheCliffsAndNotEverySmallStep() {
        val csv = """
            0,100
            15,96
            30,80
            45,78
            60,50
        """.trimIndent()
        val found = ChannelStudy.cliffs(csv)
        assertEquals(listOf(30, 60), found.map { it.atSecond })
        assertEquals(16.0, found.first().drop, 0.001)
    }

    @Test
    fun noPostsIsAStudyThatSaysThereIsNothingToStudy() {
        val said = ChannelStudy.render(ChannelStudy.study(emptyList()), "حكاية مكان")
        assertTrue(said.en.contains("no posts"))
        assertTrue(said.ar.contains("ما فيش بوستات"))
        assertFalse(said.en.contains("median 0"))
    }

    @Test
    fun theChannelsRealUploadsAreReadFromTheWorker() {
        // The shape /yt/videos really returns: numbers as strings inside statistics.
        val json = JSONObject(
            """{"ok":true,"count":2,"videos":[{"title":"اول فيديو","views":"1200","comments":"7"},{"title":"تاني","views":"300","comments":"0"}]}"""
        )
        val posts = ChannelStudy.postsFrom(json)
        assertEquals(2, posts.size)
        assertEquals(1200L, posts.first().views)
        assertEquals(7L, posts.first().comments)
    }

    @Test
    fun postsAreReadFromTheWorkersAnswer() {
        val json = JSONObject(
            """{"posts":[{"title":"اول فيديو","views":1200},{"title":"تاني","views":300},{"title":""}]}"""
        )
        val posts = ChannelStudy.postsFrom(json)
        assertEquals(2, posts.size)
        assertEquals(1200L, posts.first().views)
    }
}
