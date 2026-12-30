package com.manzouma.app.ui.components

import androidx.compose.foundation.lazy.LazyListState

/**
 * Where each page's list was left. The state lives outside the page, so closing a page and
 * coming back lands on the same row instead of jumping to the top. One entry per list; the
 * app keeps them for the life of the process.
 */
object ScrollMemory {
    val tasks = LazyListState()
    val devFile = LazyListState()
    val company = LazyListState()
    val chat = LazyListState()
    val scriptsChannels = LazyListState()

    // A day page is opened once and rarely again, so the map keeps the last few positions
    // and drops the oldest: one entry per day, for ever, is a leak that grows with the
    // calendar (review, ١٥ ديسمبر).
    private const val KEPT_DAY_LISTS = 8
    private val dayLists = object : LinkedHashMap<String, LazyListState>(KEPT_DAY_LISTS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LazyListState>?): Boolean =
            size > KEPT_DAY_LISTS
    }

    /** One list position per day page (and per day's shorts), keyed by the day's id. */
    fun day(key: String): LazyListState = dayLists.getOrPut(key) { LazyListState() }
}
