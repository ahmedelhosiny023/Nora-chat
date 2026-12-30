package com.manzouma.app.data

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A tool that fails says so. A call that was cancelled because he left the screen is not a
 * failure, and it must not leave a failure line in his conversation.
 */
class ToolCallsFailureTest {

    private val spec = ToolSpec(
        id = "web_search",
        title = "ابحث",
        about = "بتدوّر على النت",
        kind = ToolKind.PHONE,
        target = "web_search"
    )

    @Test
    fun aRealFailureIsSaidInHerWords() {
        val said = ToolCalls.failureOf(spec, IllegalStateException("no network"))
        assertTrue("the tool is named", said.ar.contains("ابحث"))
        assertTrue("and it says it did not answer", said.ar.contains("ما ردّت"))
    }

    @Test(expected = CancellationException::class)
    fun leavingTheScreenIsNotAFailure() {
        ToolCalls.failureOf(spec, CancellationException())
    }
}
