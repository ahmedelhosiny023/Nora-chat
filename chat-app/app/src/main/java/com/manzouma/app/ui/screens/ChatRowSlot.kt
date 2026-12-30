package com.manzouma.app.ui.screens

// Lifted verbatim from the tasks page: the chat thread puts every row in this slot.

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity

@Composable
internal fun CollapsingRowSlot(
    removalProgress: () -> Float,
    modifier: Modifier = Modifier,
    removalFade: () -> Float = { 1f },
    gapProgress: () -> Float = { 1f },
    content: @Composable () -> Unit
) {
    var rowHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // The gap closes once per row, so only the answer changes state, not every frame of
    // the spring that produced it (review, ١٥ ديسمبر).
    val collapsing by remember {
        androidx.compose.runtime.derivedStateOf { gapProgress() < 1f && rowHeightPx > 0 }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { if (gapProgress() >= 1f) rowHeightPx = it.height }
            .then(
                if (collapsing) {
                    Modifier
                        .height(with(density) { (rowHeightPx * gapProgress()).toDp() })
                        .clipToBounds()
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .graphicsLayer {
                    val p = removalProgress().coerceIn(0f, 1f)
                    val a = removalFade().coerceIn(0f, 1f)
                    if (p < 1f || a < 1f) {
                        // It leaves from its right edge: the row shrinks into that side
                        // while it travels a little further right, so the movement reads
                        // as the row going out instead of collapsing in place.
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        scaleX = p
                        scaleY = p
                        translationX = size.width * 0.22f * (1f - p)
                        alpha = a
                    }
                }
        ) {
            content()
        }
    }
}
