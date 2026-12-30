package com.manzouma.app.net

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A download that stopped early is a failure, not a smaller file. The server's own length is the
 * only thing that notices, because a closed connection ends the read loop without an error.
 */
class NoraApiDownloadTest {

    @Test
    fun aShortFileIsCaught() {
        assertTrue("half of what was promised", NoraApi.stoppedShort(66_736_922L, 33_000_000L))
        assertTrue("one byte short is short", NoraApi.stoppedShort(1_000L, 999L))
    }

    @Test
    fun aCompleteFileIsFine() {
        assertFalse(NoraApi.stoppedShort(1_000L, 1_000L))
    }

    @Test
    fun anUnknownLengthIsNotGuessedAt() {
        assertFalse("no Content-Length: nothing to compare", NoraApi.stoppedShort(-1L, 5L))
        assertFalse(NoraApi.stoppedShort(0L, 5L))
    }
}
