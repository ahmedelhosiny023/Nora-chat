package com.manzouma.app.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import kotlinx.coroutines.delay

/** One frame at 60 Hz: the smallest step the layout can change by. */
private const val FRAME_MS = 16L

/**
 * After a row opens, if its bottom edge sits below the list's viewport, the list moves up
 * by exactly the overflow, so a row opened near the bottom is fully readable instead of
 * growing out of the screen. Runs once the row's own spring has settled.
 */
suspend fun LazyListState.revealOpenedRow(key: Any, settleMs: Long = 0) {
    // Wait for the row to stop growing rather than for a fixed guess: the spring's settle
    // depends on how far it had to travel, so 120 ms was either early or wasted.
    var lastSize = -1
    var stableFrames = 0
    while (stableFrames < 2) {
        delay(FRAME_MS)
        val frame = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        if (frame.size == lastSize) stableFrames++ else {
            stableFrames = 0
            lastSize = frame.size
        }
    }
    if (settleMs > 0) delay(settleMs)
    val info = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
    val viewportBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    val overflow = (info.offset + info.size) - viewportBottom
    if (overflow > 0) animateScrollBy(overflow.toFloat())
}
