package com.manzouma.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/**
 * The pattern lock: three by three dots, and a finger drawing a line through them.
 *
 * It reports the dots it went through, in order, and nothing else. What the pattern means —
 * a first one being set, a later one being checked — is decided outside, so this stays a
 * drawing surface and cannot become a second place where the vault's rules live.
 */
@Composable
internal fun PatternLock(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = Color(0xFF35D6F2),
    onDone: (List<Int>) -> Unit
) {
    var picked by remember { mutableStateOf<List<Int>>(emptyList()) }
    var finger by remember { mutableStateOf<Offset?>(null) }
    var box by remember { mutableStateOf(Size.Zero) }

    Canvas(
        modifier = modifier
            .size(240.dp)
            .onSizeChanged { box = it.toSize() }
            .pointerInput(enabled, box) {
                if (!enabled || box.width <= 0f) return@pointerInput
                detectDragGestures(
                    onDragStart = { start ->
                        finger = start
                        picked = listOfNotNull(dotAt(start, box))
                    },
                    onDrag = { change, _ ->
                        finger = change.position
                        val dot = dotAt(change.position, box) ?: return@detectDragGestures
                        if (dot !in picked) picked = picked + dot
                    },
                    onDragEnd = {
                        val drawn = picked
                        picked = emptyList()
                        finger = null
                        onDone(drawn)
                    },
                    onDragCancel = {
                        picked = emptyList()
                        finger = null
                    }
                )
            }
    ) {
        val cell = size.minDimension / 3f
        fun center(index: Int): Offset {
            val row = index / 3
            val col = index % 3
            return Offset(cell * (col + 0.5f), cell * (row + 0.5f))
        }

        val dotRadius = cell * 0.13f
        for (index in 0..8) {
            drawCircle(
                color = Color.White.copy(alpha = 0.18f),
                radius = dotRadius,
                center = center(index)
            )
        }
        // The lines first, so a picked dot sits on top of its own line.
        picked.zipWithNext { from, to ->
            drawLine(
                color = accent.copy(alpha = 0.85f),
                start = center(from),
                end = center(to),
                strokeWidth = cell * 0.06f,
                cap = StrokeCap.Round
            )
        }
        val last = picked.lastOrNull()
        val at = finger
        if (last != null && at != null) {
            drawLine(
                color = accent.copy(alpha = 0.5f),
                start = center(last),
                end = at,
                strokeWidth = cell * 0.05f,
                cap = StrokeCap.Round
            )
        }
        picked.forEach { index ->
            drawCircle(color = accent, radius = dotRadius * 1.5f, center = center(index))
        }
    }
}

/** Which dot a finger is over, or null between them. Pure, so the rule is testable. */
internal fun dotAt(position: Offset, box: Size, grid: Int = 3): Int? {
    if (box.width <= 0f || box.height <= 0f) return null
    val cellW = box.width / grid
    val cellH = box.height / grid
    if (cellW <= 0f || cellH <= 0f) return null
    val col = (position.x / cellW).toInt()
    val row = (position.y / cellH).toInt()
    if (col !in 0 until grid || row !in 0 until grid) return null
    // The middle of a cell counts; the outer ring of a cell does not, so a line drawn
    // between two dots does not grab the one it passed near.
    val cx = cellW * (col + 0.5f)
    val cy = cellH * (row + 0.5f)
    val reach = minOf(cellW, cellH) * 0.42f
    val dx = position.x - cx
    val dy = position.y - cy
    if (dx * dx + dy * dy > reach * reach) return null
    return row * grid + col
}
