package com.manzouma.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize

/**
 * How the blur grows across the header band: [slices] passes stacked from the band's top
 * down, each one blurred a little less than the one above it, so the blur deepens
 * gradually instead of stepping. The last pass is almost sharp, which is what makes the
 * band end without a line.
 *
 * Real RenderEffect blur (Android 13+ is the app's floor now), never a fade standing in
 * for it.
 */
data class BlurRadiusSpec(
    /** How far below the top of the content the band starts. Nothing is drawn above it. */
    val bandTop: Dp = 0.dp,
    /** How tall the band is. */
    val bandHeight: Dp,
    /** The hardest blur, at the band's bottom edge. */
    val maxRadius: Dp = 16.dp,
    val slices: Int = 6
)

/**
 * Draws the content once into a layer, then draws that one layer again for each slice of
 * the band with a different blur radius. The content itself is composed and laid out
 * once: only the draw is repeated, so a list keeps one state and one scroll.
 */
fun Modifier.progressiveBlur(spec: BlurRadiusSpec): Modifier = composed {
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val bandTopPx = with(density) { spec.bandTop.toPx() }
    val bandPx = with(density) { spec.bandHeight.toPx() }
    val maxPx = with(density) { spec.maxRadius.toPx() }
    val slices = spec.slices.coerceAtLeast(1)
    this.drawWithContent {
        if (bandPx <= 0.5f) {
            drawContent()
            return@drawWithContent
        }
        // Only the band is recorded, with slack above and below equal to twice the hardest
        // radius, so the blur near the band's two edges samples exactly the pixels it
        // sampled when the whole list was in the layer. The slack is clipped away below.
        val padPx = maxPx * 2f + 2f
        val regionTop = (bandTopPx - padPx).coerceAtLeast(0f)
        val regionBottom = (bandTopPx + bandPx + padPx).coerceAtMost(size.height)
        val regionHeight = (regionBottom - regionTop).coerceAtLeast(1f)
        // The layer is only as tall as the band plus its slack, and its own translation
        // puts the page's coordinates back: the strip it holds is exactly the band region.
        layer.translationY = -regionTop
        layer.record(
            density = this,
            layoutDirection = layoutDirection,
            size = IntSize(size.width.toInt(), regionHeight.toInt())
        ) {
            this@drawWithContent.drawContent()
        }
        // Everything below the band is the list itself, sharp, straight from the content:
        // no layer, no second copy. Nothing above the band's top edge is drawn at all.
        clipRect(top = bandTopPx + bandPx) { this@drawWithContent.drawContent() }
        // The band: the recorded strip blurred harder and harder towards its top edge, then
        // faded to nothing right at that edge, so a row is fully gone the moment it reaches
        // the line and there is no trace of it above.
        val bounds = Rect(0f, bandTopPx, size.width, bandTopPx + bandPx)
        drawIntoCanvas { canvas ->
            canvas.saveLayer(bounds, Paint())
            val sliceHeight = bandPx / slices
            for (i in 0 until slices) {
                // A row enters at the band's bottom edge sharp and full strength, and is
                // hardest blurred at its top edge, where it is already gone.
                val t = 1f - (i + 0.5f) / slices
                val r = maxPx * t
                layer.renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
                canvas.save()
                canvas.clipRect(
                    0f,
                    bandTopPx + i * sliceHeight,
                    size.width,
                    bandTopPx + (i + 1) * sliceHeight
                )
                drawLayer(layer)
                canvas.restore()
            }
            layer.renderEffect = null
            drawRect(
                // Visible where the band starts, gone at the edge it ends on.
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black,
                    startY = bandTopPx,
                    endY = bandTopPx + bandPx
                ),
                blendMode = BlendMode.DstIn
            )
            canvas.restore()
        }
    }
}
