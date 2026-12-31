package com.manzouma.app.ui.components

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.TileMode
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.ui.graphics.GraphicsLayerScope
import kotlin.math.absoluteValue
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import kotlin.math.abs
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.min
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.manzouma.app.ui.theme.ObsidianBase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Light spring press scale to 0.97f and back with zero grey highlight/ripple,
 * then invokes [onClick] after the rebound begins so every tap clearly exhibits its spring motion first.
 */
/**
 * How long the finger may stay on a control that starts a page before it stops counting
 * as a tap. Longer than this and nothing opens, and a lift after it opens nothing either.
 */
private const val PRESS_OPEN_WINDOW_MS = 250L

/**
 * Render only: a still cannot hold a finger on a control, so this draws every control at
 * its pressed size with its ring up, so the press can be photographed. Nothing in the app
 * ever sets it.
 */
object PressPreview {
    @JvmField var on: Boolean = false
}

fun Modifier.springPressable(
    enabled: Boolean = true,
    // The app's one press, drawn on the control's own outline: while the finger is down a
    // lit cyan ring comes up over the rim, so the answer is seen as well as felt. Off by
    // default so a control whose shape is not a simple rounded rectangle keeps exactly the
    // press it had; every control in Ahmed's list passes its own corner radius.
    pressGlow: Dp = 0.dp,
    // Fired on the lift, for a press that stayed inside the open window: the control
    // opens only for a tap, never for a press that is held or dragged.
    onPress: (() -> Unit)? = null,
    // Fired when that press turns into something else - a scroll drag, or a release
    // outside the control - so whatever the press started can be taken back.
    onPressCancel: (() -> Unit)? = null,
    // لو صاحب الزر عايز يقرأ حالة الضغط بنفسه (دايرة الكومبوزر بتعمل كده)، بيمرر
    // الـ interaction source بتاعه بدل ما كل واحد يعمل واحد لوحده.
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit
): Modifier = composed {
    val ownSource = remember { MutableInteractionSource() }
    val source = interactionSource ?: ownSource
    // Press state comes from the clickable's own interaction source, so the visual and
    // the click are one gesture: nothing is written to state from a pointer handler, the
    // modifier chain is never rebuilt mid-gesture, and the click is not wrapped in a
    // coroutine. The tap fires once, on the up event, the moment it happens.
    // The press is read straight off the interaction stream and the scale lives in an
    // Animatable that only the draw phase reads. Nothing here waits for a recomposition:
    // on a heavy screen the old pressed-state read could sit a frame or more before the
    // motion was allowed to start.
    val scale = remember { Animatable(1f) }
    // A long press is not a tap. Only controls that asked to be told about a cancelled
    // press watch for it, so every other button keeps its old behaviour exactly.
    val watchesLongPress = onPressCancel != null
    // The callbacks are read through the latest state: the effect and the clickable below
    // outlive a recomposition, so a lambda that closes over an older composition would
    // call the older handler.
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnPressCancel by rememberUpdatedState(onPressCancel)
    val currentOnClick by rememberUpdatedState(onClick)
    val longPressed = remember { mutableStateOf(false) }
    // Every button answers the finger (Ahmed: haptic feedback).
    val haptic = LocalHapticFeedback.current
    // A quick tap lifts the finger before the dip has travelled. Finish the dip, then
    // settle back, so every tap shows the same press.
    // The lift springs the control back on Ahmed's press spring (damping 0.85,
    // stiffness 1754.6). A press that turned into a drag does not spring at all: it is
    // put back the moment the gesture stops being a tap.
    suspend fun settlePress(anim: Animatable<Float, *>) {
        anim.animateTo(1f, Motion.pressScale())
    }
    LaunchedEffect(source) {
        source.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (watchesLongPress) {
                    coroutineScope {
                        longPressed.value = false
                        // The dip is instant, not animated: the control is at 0.97 on the
                        // first frame under the finger.
                        scale.snapTo(Motion.PRESS_SCALE)
                        // Held past the window: this is not a tap, so nothing opens and
                        // the lift will not fire the click either.
                        // The window can only run out here: the await is never answered.
                        withTimeoutOrNull(PRESS_OPEN_WINDOW_MS) { awaitCancellation() }
                        longPressed.value = true
                    }
                } else {
                    currentOnPress?.invoke()
                    scale.snapTo(Motion.PRESS_SCALE)
                }
                }
                is PressInteraction.Cancel -> {
                    // The press turned into a drag (a scroll took the gesture) or left the
                    // control: it goes back to full size at once, with no animation.
                    if (watchesLongPress) longPressed.value = true
                    currentOnPressCancel?.invoke()
                    scale.snapTo(1f)
                }
                is PressInteraction.Release -> {
                    // A short press opens here, on the lift inside the window; a press
                    // that outlived the window opens nothing.
                    if (watchesLongPress && !longPressed.value) currentOnPress?.invoke()
                    settlePress(scale)
                }
            }
        }
    }
    this
        // The press scale is drawn, not layered. A graphicsLayer here would put a layer on
        // every control in the app, and every layer costs a matrix and an inverse matrix in
        // each hit test. Drawn at the same scale about the same centre, the press looks the
        // same and the touch path stays free of it.
        .drawWithContent {
            val s = if (PressPreview.on) Motion.PRESS_SCALE else scale.value
            if (s == 1f) {
                drawContent()
            } else {
                scale(s, pivot = center) {
                    this@drawWithContent.drawContent()
                }
            }
            // The ring, on the same spring: as deep as the dip is far.
            if (pressGlow > 0.dp && s < 1f) {
                val travelled = ((1f - s) / (1f - Motion.PRESS_SCALE)).coerceIn(0f, 1f)
                drawRoundRect(
                    color = Color(0xFF35D6F2).copy(alpha = 0.80f * travelled),
                    cornerRadius = CornerRadius(pressGlow.toPx(), pressGlow.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        // The press reads through the spring scale alone: no wash, no ripple, nothing
        // painted inside the control that could freeze on screen.
        .clickable(
            enabled = enabled,
            interactionSource = source,
            indication = null,
            role = Role.Button,
            onClick = { if (!(watchesLongPress && longPressed.value)) currentOnClick() }
        )
}

/**
 * The list's fling: Apple's decay instead of the platform's. The finger drives the list
 * one to one while it is down; on the lift the list keeps going on
 * exponentialDecay(frictionMultiplier = 0.477), which is the iOS feel. No snapping.
 * The platform's stretch bounce at the ends is left on: it is the rubber band Ahmed
 * asked for, and nothing here turns it off.
 */
class DecayFlingBehavior(
    private val decay: DecayAnimationSpec<Float>
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        var lastValue = 0f
        // The contract of performFling is the velocity the list still has, so a fling that
        // follows this one carries on from it. Returning the distance travelled (what this
        // used to do) told the scroll system the list was still moving at a speed measured
        // in pixels, which is a different quantity and never reaches zero.
        var remainingVelocity = initialVelocity
        if (abs(initialVelocity) < 1f) return initialVelocity
        AnimationState(
            initialValue = 0f,
            initialVelocity = initialVelocity
        ).animateDecay(decay) {
            val delta = value - lastValue
            val consumed = scrollBy(delta)
            lastValue = value
            remainingVelocity = velocity
            // The list hit its end: stop the decay instead of letting it run on.
            if (abs(delta - consumed) > 0.5f) {
                remainingVelocity = 0f
                cancelAnimation()
            }
        }
        return remainingVelocity
    }
}

@Composable
fun rememberDecayFling(): FlingBehavior =
    remember {
        DecayFlingBehavior(
            exponentialDecay(frictionMultiplier = Motion.SCROLL_FRICTION_MULTIPLIER)
        )
    }

/**
 * The top fade: a row dims and shrinks as its bottom leaves the top of the list, and only
 * there. Ahmed's code, applied as he wrote it: the fade zone is the top quarter of the
 * viewport, the factor is how far the row's bottom has travelled through it, alpha is that
 * factor, and the scale runs from 0.94 at the very top to its own size below the zone.
 *
 * Everything is read and written in the draw phase: the two snapshot reads at the top are
 * what redraw the layer while the list scrolls, and the layout info is read here rather
 * than in the composition, so no row is recomposed by a scroll.
 */
// The fade is written on the modifier element itself rather than in a composable, so lint
// calls the `composed` wrapper unnecessary. Turning it into a bare graphicsLayer was tried
// and dropped a bubble's own label (ButtonsWorkTest.aReplyToAPhotoSaysWhatItAnswers); the
// wrapper stays, and the warning is written down here instead of left in the report.
@Suppress("UnnecessaryComposedModifier")
fun Modifier.iosTopFade(listState: LazyListState, index: Int): Modifier = composed {
    this.graphicsLayer {
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemIndex
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemScrollOffset
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index }
        if (item == null) {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
        } else {
            applyTopFade(this, item, info)
        }
    }
}

/**
 * The same fade, matched by the row's own key. A list that carries more than one section
 * cannot use the section's index: the lazy list counts every item in the screen, so the
 * key is the only thing that finds the right row.
 */
// Same wrapper, same reason as the index overload above.
@Suppress("UnnecessaryComposedModifier")
fun Modifier.iosTopFade(listState: LazyListState, key: Any): Modifier = composed {
    this.graphicsLayer {
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemIndex
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemScrollOffset
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == key }
        if (item == null) {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
        } else {
            applyTopFade(this, item, info)
        }
    }
}

/**
 * The same fade, measured on the row it is drawing and capped at [maxZoneHeight].
 *
 * The forward list takes the zone from the first visible item, which works where every row
 * is the same height: the first one is the row. On a page whose rows differ, and whose list
 * opens with a heading that is not a row at all, that zone belongs to the wrong item, so the
 * rows below it barely move. Here every row dissolves over the last
 * min(its own height, maxZoneHeight) of its travel, whatever is above it.
 */
fun Modifier.iosTopFadeCapped(
    listState: LazyListState,
    key: Any,
    maxZoneHeight: Dp
): Modifier = composed {
    val maxZonePx = with(LocalDensity.current) { maxZoneHeight.toPx() }
    this.graphicsLayer {
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemIndex
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemScrollOffset
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == key }
        if (item == null) {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
        } else {
            applyTopFadeOwnRow(this, item, info, maxZonePx)
        }
    }
}

/**
 * The same fade for a list that is laid out from its end (`reverseLayout = true`), such as
 * the chat thread. A reversed list measures every item from the bottom of the viewport, so
 * the plain version would dissolve the newest rows at the bottom instead of the rows leaving
 * at the top. Here an item's bottom edge is measured back from the viewport's end, and the
 * dissolve zone is capped: chat rows are not one height, and a long message must not open a
 * dissolve band the size of the screen.
 */
fun Modifier.iosTopFadeReversed(
    listState: LazyListState,
    key: Any,
    maxZoneHeight: Dp
): Modifier = composed {
    val maxZonePx = with(LocalDensity.current) { maxZoneHeight.toPx() }
    this.graphicsLayer {
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemIndex
        @Suppress("UNUSED_EXPRESSION") listState.firstVisibleItemScrollOffset
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == key }
        if (item == null) {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
        } else {
            applyTopFadeReversed(this, item, info, maxZonePx)
        }
    }
}

/**
 * One row's share of the top fade in a reversed list. In that layout the item's offset is
 * its distance from the viewport's end, so the row's visual bottom sits at
 * `viewportEndOffset - offset`, and its distance from the top of the viewport is that minus
 * the viewport's start. Everything else is the same fade the forward list uses.
 */
private fun applyTopFadeReversed(
    layer: GraphicsLayerScope,
    item: LazyListItemInfo,
    info: LazyListLayoutInfo,
    maxZonePx: Float
) {
    val rowHeight = info.visibleItemsInfo.firstOrNull()?.size?.toFloat() ?: 0f
    val viewportHeight = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    val zone = when {
        rowHeight > 0f && maxZonePx > 0f -> minOf(rowHeight, maxZonePx)
        rowHeight > 0f -> rowHeight
        else -> viewportHeight * Motion.TOP_FADE_ZONE
    }
    val bottomFromTop = (info.viewportEndOffset - item.offset - info.viewportStartOffset).toFloat()
    val fadeFactor = if (zone > 0f && bottomFromTop < zone) {
        (bottomFromTop / zone).coerceIn(0f, 1f)
    } else {
        1f
    }
    layer.alpha = fadeFactor
    val scale = Motion.TOP_FADE_BASE_SCALE + Motion.TOP_FADE_SCALE_RANGE * fadeFactor
    layer.scaleX = scale
    layer.scaleY = scale
    // Same as the forward list: it sinks into the top of the list towards its own bottom
    // edge instead of collapsing in place.
    layer.transformOrigin = TransformOrigin(0.5f, 1f)
}

/**
 * One row's share of the fade, measured on the row's own height and capped. The same factor
 * drives the alpha and the scale, with the same pivot: only the zone's source differs.
 */
private fun applyTopFadeOwnRow(
    layer: GraphicsLayerScope,
    item: LazyListItemInfo,
    info: LazyListLayoutInfo,
    maxZonePx: Float
) {
    val viewportHeight = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    val ownHeight = item.size.toFloat()
    val zone = when {
        ownHeight > 0f && maxZonePx > 0f -> minOf(ownHeight, maxZonePx)
        ownHeight > 0f -> ownHeight
        else -> viewportHeight * Motion.TOP_FADE_ZONE
    }
    val itemBottom = (item.offset + item.size) - info.viewportStartOffset
    val fadeFactor = if (zone > 0f && itemBottom < zone) {
        (itemBottom / zone).coerceIn(0f, 1f)
    } else {
        1f
    }
    layer.alpha = fadeFactor
    val scale = Motion.TOP_FADE_BASE_SCALE + Motion.TOP_FADE_SCALE_RANGE * fadeFactor
    layer.scaleX = scale
    layer.scaleY = scale
    layer.transformOrigin = TransformOrigin(0.5f, 1f)
}

/**
 * The list's top dissolve, as a mask over the list itself.
 *
 * A row's own alpha only reaches the pixels that row draws, and on a page whose rows are
 * translucent glass over the page's own photo, fading them barely changes what the eye sees.
 * This punches the whole list out instead: everything crossing the top of the list — card,
 * rim, fill and all — is multiplied down by a vertical gradient over [zoneHeight], so the
 * dissolve is on screen and not only in a layer's alpha. At rest nothing is inside the band
 * (the first row starts below it), so the offscreen layer is skipped entirely and the list
 * draws straight to the screen.
 */
// The gradient's two ends, made once instead of a new list on every frame.
private val DISSOLVE_COLORS = listOf(Color.Transparent, Color.Black)

/** What the mask keeps between frames: the layer's paint and the gradient it last built. */
private class DissolveCache {
    val paint = Paint()
    var band: Float = -1f
    var brush: Brush? = null
}

fun Modifier.topDissolveMask(
    listState: LazyListState,
    zoneHeight: Dp
): Modifier = composed {
    val zonePx = with(LocalDensity.current) { zoneHeight.toPx() }
    // The layer's paint and the gradient are kept between frames: both were allocated on
    // every drawn frame of the scroll (review, ١٥ ديسمبر). They live in a plain holder, not
    // in state, so caching them never asks for a recomposition.
    val cache = remember { DissolveCache() }
    this.drawWithContent {
        // Read in the draw phase: a scroll frame redraws the list, it never recomposes it.
        val moved = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        val band = zonePx.coerceAtMost(size.height)
        if (!moved || band <= 0f) {
            drawContent()
        } else {
            drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), cache.paint)
            drawContent()
            // DstIn keeps the list and multiplies its alpha by this gradient: nothing at the
            // very top, the row's full self one band below it.
            if (cache.band != band || cache.brush == null) {
                cache.brush = Brush.verticalGradient(
                    colors = DISSOLVE_COLORS,
                    startY = 0f,
                    endY = band
                )
                cache.band = band
            }
            drawRect(
                brush = cache.brush!!,
                size = Size(size.width, band),
                blendMode = BlendMode.DstIn
            )
            drawContext.canvas.restore()
        }
    }
}

/** One row's share of the top fade, written straight onto the layer. */
private fun applyTopFade(
    layer: GraphicsLayerScope,
    item: LazyListItemInfo,
    info: LazyListLayoutInfo,
    maxZonePx: Float = 0f
) {
    // The fade runs over one row's height, measured from the list itself. The share of
    // the viewport is only the fallback for the frame before any row has been measured.
    val rowHeight = info.visibleItemsInfo.firstOrNull()?.size?.toFloat() ?: 0f
    val viewportHeight = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    val fadeZoneHeight = when {
        rowHeight > 0f && maxZonePx > 0f -> minOf(rowHeight, maxZonePx)
        rowHeight > 0f -> rowHeight
        else -> viewportHeight * Motion.TOP_FADE_ZONE
    }
    val itemBottom = (item.offset + item.size) - info.viewportStartOffset
    val fadeFactor = if (fadeZoneHeight > 0f && itemBottom < fadeZoneHeight) {
        (itemBottom / fadeZoneHeight).coerceIn(0f, 1f)
    } else {
        1f
    }
    layer.alpha = fadeFactor
    val scale = Motion.TOP_FADE_BASE_SCALE + Motion.TOP_FADE_SCALE_RANGE * fadeFactor
    layer.scaleX = scale
    layer.scaleY = scale
    // The row shrinks towards its own bottom edge, not towards its middle, so it sinks
    // into the top of the list instead of collapsing in place.
    layer.transformOrigin = TransformOrigin(0.5f, 1f)
}

/**
 * The press dip for a surface that is not itself a button: a row, a card, anything the
 * finger lands on that has no click of its own. The dip is drawn, never laid out, and the
 * gesture is only watched, never consumed, so a scroll that starts on the surface still
 * scrolls and takes the dip back the moment it does.
 */
fun Modifier.pressDip(scale: Animatable<Float, *>): Modifier = composed {
    // The gesture is watched here; the animation runs on the composition's own scope,
    // because a pointer loop may not start an animation itself.
    val scope = rememberCoroutineScope()
    pointerInput(Unit) {
        awaitEachGesture {
            // Observed, not consumed: the list's own scroll still gets the gesture.
            awaitFirstDown(requireUnconsumed = false)
            scope.launch { scale.snapTo(Motion.PRESS_SCALE) }
            val up = waitForUpOrCancellation()
            if (up != null) {
                // A tap: the surface springs back on the same press spring as every control.
                scope.launch { scale.animateTo(1f, Motion.pressScale()) }
            } else {
                // The gesture became a drag, or left the surface: full size at once.
                scope.launch { scale.snapTo(1f) }
            }
        }
    }
}

/**
 * The approved press pulse for a control that has to move as one piece: the whole thing
 * snaps to 0.97 under the finger and springs back on the lift, with no ripple.
 *
 * Applied first in the chain, so the layer wraps the control's own background and rim,
 * not only what is drawn after it. Ahmed's numbers (iOS interactive spring, ١٢ ديسمبر).
 */
fun Modifier.pressPulse(
    source: MutableInteractionSource? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = source ?: remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                // The same press every control in the app carries: 0.97 at once under the
                // finger, back on the press spring, and straight back on a drag.
                is androidx.compose.foundation.interaction.PressInteraction.Press ->
                    scale.snapTo(Motion.PRESS_SCALE)
                is androidx.compose.foundation.interaction.PressInteraction.Release ->
                    scale.animateTo(1f, Motion.pressScale())
                is androidx.compose.foundation.interaction.PressInteraction.Cancel ->
                    scale.snapTo(1f)
            }
        }
    }
    this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            role = androidx.compose.ui.semantics.Role.Button,
            onClick = onClick
        )
}

/**
 * Staggered entrance reveal for list rows and cards (smooth, zero scroll lag).
 */
/**
 * Off in still renders: every entrance lands already settled instead of starting at alpha 0, so a
 * captured frame shows the real layout rather than the first animation frame.
 */
object UiMotion {
    var enabled = true
}

@Composable
fun StaggeredRowEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    // Changes whenever the screen holding these rows is opened again. A page that is
    // kept composed between opens would otherwise show its rows already settled; this
    // replays the same entrance on every open, as before.
    replayKey: Any? = Unit,
    content: @Composable () -> Unit
) {
    // The rows arrive from the top down: the first row goes at once and each row under it
    // waits one more step, then fades in and rises the last few dp on the enter spring. Both
    // values are Animatable and read in the draw phase, so a row is never recomposed per
    // frame of its own entrance.
    // A row that has already arrived starts settled: the flag survives the row leaving the
    // screen, so a row scrolled back into view must not replay an entrance the eye already
    // saw. The first appearance is untouched — it still starts at zero and runs the same
    // stagger and spring.
    var hasEntered by rememberSaveable(replayKey) { mutableStateOf(false) }
    val settled = !UiMotion.enabled || hasEntered
    val alpha = remember(replayKey) { Animatable(if (settled) 1f else 0f) }
    val riseDp = remember(replayKey) { Animatable(if (settled) 0f else 10f) }
    LaunchedEffect(replayKey, index) {
        if (settled) {
            alpha.snapTo(1f)
            riseDp.snapTo(0f)
            return@LaunchedEffect
        }
        delay((index.coerceAtMost(Motion.ROW_STAGGER_MAX_STEPS) * Motion.ROW_STAGGER_MS).toLong())
        launch { alpha.animateTo(1f, Motion.enter()) }
        riseDp.animateTo(0f, Motion.enter())
        hasEntered = true
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                this.alpha = alpha.value
                translationY = riseDp.value.dp.toPx()
            }
    ) {
        content()
    }
}

/**
 * Smooth vertical slide-down / slide-up expansion for in-screen rows, timed by the Motion tokens
 * (M3 medium2 opening, short4 closing).
 */
@Composable
fun SlideDownExpandContent(
    expanded: Boolean,
    // The row slide: when a caller names a spring, the same one runs the open and the
    // close, so the row returns at the speed it arrived. The height animation is layout,
    // not recomposition, and the rows below travel with it because they are laid out
    // after it — no stagger, no per-row animation of their own.
    slideSpec: FiniteAnimationSpec<IntSize>? = null,
    content: @Composable () -> Unit
) {
    if (!UiMotion.enabled) {
        if (expanded) content()
        return
    }
    if (slideSpec != null) {
        // The row's own animateContentSize already owns the height on this spring. The
        // content only fades, so there is exactly one height animation: the card grows
        // and the rows below travel with it, and nothing outruns the card while it opens.
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(animationSpec = Motion.fade()),
            exit = fadeOut(animationSpec = Motion.fade())
        ) {
            content()
        }
        return
    }
    val openSpec: FiniteAnimationSpec<IntSize> = Motion.enter()
    val closeSpec: FiniteAnimationSpec<IntSize> = Motion.exit()
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(
            animationSpec = openSpec
        ) + fadeIn(
            animationSpec = Motion.fade()
        ),
        exit = shrinkVertically(
            animationSpec = closeSpec
        ) + fadeOut(
            animationSpec = Motion.fade()
        )
    ) {
        content()
    }
}

/**
 * Animated integer counter for task filter badges and summary metrics.
 */
@Composable
fun rememberAnimatedCounter(target: Int): Int {
    if (!UiMotion.enabled) return target
    val animated by animateIntAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 1800f),
        label = "counter_int"
    )
    return animated
}

/**
 * Helper to record root bounds of any tappable origin element.
 */
fun Modifier.captureOriginBounds(
    onBoundsCaptured: (Rect) -> Unit
): Modifier = this.onGloballyPositioned { coordinates ->
    onBoundsCaptured(coordinates.boundsInRoot())
}




/**
 * A page's open and close in one place: the window grows out of the card that was
 * pressed, the page's content fades in behind it and the card itself fades out. The app
 * and a render harness both drive this, so the film is the same code the app runs.
 */
class PageMotionState(initial: Float = 1f) {

    /** The growing window: 0 at the card, 1 at the full page. */
    val shape = Animatable(initial)
    /** The page's content: 0 until 80 ms, then 1 over 180 ms. */
    val content = Animatable(if (initial >= 1f) 1f else 0f)
    /** The card the page came from: 1 on the home, 0 once the page has taken over. */
    val sourceCard = Animatable(1f)

    suspend fun open() {
        shape.snapTo(0f)
        content.snapTo(0f)
        sourceCard.snapTo(1f)
        coroutineScope {
            launch { sourceCard.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 1200f), initialVelocity = sourceCard.velocity) }
            launch {
                delay(Motion.PAGE_CONTENT_DELAY_MS.toLong())
                content.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 900f), initialVelocity = content.velocity)
            }
            shape.animateTo(1f, Motion.pageEnter(), initialVelocity = shape.velocity)
        }
    }

    suspend fun close() {
        coroutineScope {
            launch { sourceCard.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 1200f), initialVelocity = sourceCard.velocity) }
            launch { content.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 900f), initialVelocity = content.velocity) }
            shape.animateTo(0f, Motion.pageExit(), initialVelocity = shape.velocity)
        }
    }
}

class WarmUpState internal constructor() {
    var recorded: Boolean = false
    var done: Boolean = false

    private val ready = CompletableDeferred<Unit>()
    private val shown = CompletableDeferred<Unit>()

    fun markReady() {
        if (!ready.isCompleted) ready.complete(Unit)
    }

    suspend fun awaitReady() {
        ready.await()
    }

    /** Called once the opening screen has been drawn and the app is on screen. */
    fun markShown() {
        if (!shown.isCompleted) shown.complete(Unit)
    }

    /** Returns only after the opening screen is drawn: the warm-up waits for this. */
    suspend fun awaitShown() {
        shown.await()
    }
}

/**
 * Rasterises the recorded layer into throw-away bitmaps so every glyph, gradient shader
 * and pipeline it needs is already built before it is first drawn on screen. The bitmap
 * is never shown and never kept; only the platform's own caches stay warm.
 */
private suspend fun rasteriseForWarmUp(layer: GraphicsLayer, passes: Int) {
    repeat(passes) {
        // The bitmap is only there to make the pipeline build it: without the recycle every
        // warm-up left a full-screen bitmap for the collector (review, ١٥ ديسمبر).
        runCatching { layer.toImageBitmap().asAndroidBitmap().recycle() }
        .onFailure { android.util.Log.w("Manzouma", "MotionPrimitives.kt:rasteriseForWarmUp failed", it) }
    }
}

/**
 * Applies API-gated 24dp blur (API 31+) or plain translucent scrim on API < 31 without faking blur.
 */
@Composable
fun BackdropBlurLayer(
    // Read in the draw phase, so a page opening does not recompose the screen behind it
    // on every frame.
    progress: () -> Float,
    modifier: Modifier = Modifier,
    // Draws the backdrop once into a throw-away bitmap with the same 24dp blur the first
    // transition will use, so the blur pipeline is already built when a page opens.
    warmUp: Boolean = false,
    // A blur strength held fixed for the whole motion. Null keeps the old behaviour,
    // where the radius follows the progress and therefore changes on every frame.
    frozenBlur: Float? = null,
    content: @Composable () -> Unit
) {
    // Nothing here reads the progress while composing: the scrim below reads it in the
    // draw phase, so a page opening never recomposes this screen. The strength was read
    // here into a value nothing used, which recomposed the whole layer for nothing
    // (review, ١٥ ديسمبر).
    val scrimAlpha = 0.22f
    val density = LocalDensity.current
    val warmLayer = rememberGraphicsLayer()
    val warm = remember { WarmUpState() }
    val blurRadiusPx = with(density) { 24.dp.toPx() }

    if (warmUp) {
        LaunchedEffect(Unit) {
            var waited = 0
            while (!warm.recorded && waited < 10) {
                withFrameNanos { }
                waited++
            }
            if (warm.recorded && !warm.done) {
                warm.done = true
                warmLayer.renderEffect =
                    BlurEffect(blurRadiusPx, blurRadiusPx, TileMode.Clamp)
                rasteriseForWarmUp(warmLayer, passes = 1)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // No real blur during a page motion. A full-screen blur layer is re-rastered on
        // every frame of the expand and is the most expensive thing on this screen; the
        // motion reads on its fade and its scrim alone. Turning it on is a decision, not a
        // tidy-up: it changes what every page looks like while it opens.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    if (warmUp && !warm.recorded) {
                        warmLayer.record(
                            density = this,
                            layoutDirection = layoutDirection,
                            size = IntSize(size.width.toInt(), size.height.toInt())
                        ) {
                            this@drawWithContent.drawContent()
                        }
                        warm.recorded = true
                    }
                }
        ) {
            content()
        }
        // The scrim follows the progress, read here in the draw phase.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    val p = progress().coerceIn(0f, 1f)
                    if (p > 0.01f) {
                        drawRect(color = Color.Black, alpha = scrimAlpha * p)
                    }
                }
        )
    }
}


/**
 * While [active], this layer takes every touch on its whole area and consumes it on the
 * Initial pass, before any child underneath sees it.
 *
 * The page that opens stays over a home that is still composed, so the home can slide out
 * of its way. A quick tap used to land on the card behind and open a second page; this is
 * what stops that. Inert when [active] is false, so the layer behaves normally when nothing
 * is over it.
 */
fun Modifier.blockTouchesWhile(active: Boolean): Modifier = this.pointerInput(active) {
    if (!active) return@pointerInput
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        }
    }
}
