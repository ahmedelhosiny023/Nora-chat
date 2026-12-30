package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The frames a video is boiled down to, and what he is told when there is nothing to send. */
class VideoBriefTest {

    @Test
    fun framesAreSpreadAcrossTheWholeVideoNotJustTheStart() {
        val moments = VideoBrief.moments(60_000, 6)
        assertEquals(6, moments.size)
        assertTrue("not the first frame", moments.first() > 5_000)
        assertTrue("and not past the end", moments.last() < 60_000)
        assertTrue("evenly spaced", moments.zipWithNext().all { (a, b) -> b - a == moments[1] - moments[0] })
    }

    @Test
    fun aVeryShortVideoStillStaysInsideItsOwnLength() {
        val moments = VideoBrief.moments(500, 6)
        assertTrue("something to look at", moments.isNotEmpty())
        assertTrue("and all of it inside the video", moments.all { it in 1..499 })
        assertEquals("a video of no length has no frames", emptyList<Long>(), VideoBrief.moments(0, 6))
    }

    @Test
    fun aLongTranscriptIsCutWithTheCutMarked() {
        val long = "كلمة ".repeat(4_000)
        val trimmed = VideoBrief.trimTranscript(long, 100)
        assertTrue(trimmed.endsWith("[الباقي مقصوص]"))
        assertTrue("no longer than the limit plus the mark", trimmed.length < 140)
        assertEquals("short text is left alone", "تمام", VideoBrief.trimTranscript("تمام", 100))
    }

    @Test
    fun theThreeCasesSaySomethingTrue() {
        assertTrue(VideoBrief.note(0, "", 60_000).ar.contains("ما قدرت أقرأ"))
        assertTrue(VideoBrief.note(6, "", 90_000).ar.contains("ما في كلام"))
        val ok = VideoBrief.note(6, "كلام", 120_000).ar
        assertTrue(ok.contains("٢") || ok.contains("2"))
        assertTrue(ok.contains("6") || ok.contains("٦"))
    }
}
