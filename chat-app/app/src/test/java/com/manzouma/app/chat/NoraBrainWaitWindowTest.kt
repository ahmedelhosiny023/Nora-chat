package com.manzouma.app.chat

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app waits as long as the server can still be working on his message.
 *
 * The worker holds a claimed request id for 180 seconds. A client that gives up after seven
 * of them calls a live request dead - which is what happened to his first voice note on
 * 30 Dec: 409 "still_working" painted as «ما وصلتش».
 */
class NoraBrainWaitWindowTest {

    /** 180s is the worker's claim window; the waits must cover it before anything is failed. */
    @Test
    fun theWaitsCoverTheServersClaimWindow() {
        val total = NoraBrain.retryWaitsMs.sum()
        assertTrue("the waits add up to $total ms, less than the 180000 ms claim", total >= 180_000L)
    }

    /** And it still answers quickly when the server answers quickly: no long first wait. */
    @Test
    fun theFirstWaitIsShort() {
        assertTrue("the first wait is ${NoraBrain.retryWaitsMs.first()} ms", NoraBrain.retryWaitsMs.first() <= 5_000L)
    }
}
