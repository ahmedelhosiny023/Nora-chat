package com.manzouma.app.ui.components

import androidx.core.graphics.scale
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manzouma.app.R
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.manzouma.app.ui.theme.*

/**
 * Reserves the status-bar-height band at the top even while the bar is hidden in
 * fullscreen, so nothing sits under the clock, wifi and signal.
 */
@androidx.compose.runtime.Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun Modifier.statusBarBand(): Modifier = this
    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
    .padding(top = 8.dp)

/**
 * The one backdrop blur every page draws: the strength the chat page already had. The
 * home keeps the surface it has always had, unblurred, so nothing about it changes.
 */
val AppBackdropBlur = 13.5.dp

/** The backdrop currently painted behind the screens, shared so glass cards can blur it. */
val LocalAppBackdrop = staticCompositionLocalOf<ImageBitmap?> { null }

/**
 * The same backdrop, already blurred and baked into the APK. A glass surface draws this
 * inside itself instead of blurring anything at runtime: layer two of the five.
 */
val LocalAppBackdropBlurred = staticCompositionLocalOf<ImageBitmap?> { null }

val ManzumaBackdropTop = Color(0xFFFFFFFF)
val ManzumaBackdropBottom = Color(0xFFF0F2F5)

/** The backdrop's own gradient, built once instead of on every recomposition (١٧ ديسمبر). */
private val BackdropBrush = Brush.verticalGradient(
    colors = listOf(ManzumaBackdropTop, ManzumaBackdropBottom)
)

/**
 * Clean light vertical gradient backdrop (white to very light gray) across all screens,
 * without any 40% horizon band or gray bar below the counters.
 */

@Composable
fun ManzumaScreenBackdrop(
    modifier: Modifier = Modifier,
    strictSolidBelow40: Boolean = false,
    customBackground: ImageBitmap? = null,
    // Off by default: the home keeps the surface it has always had. Every other page
    // asks for [AppBackdropBlur] and gets the same blur, the chat included. The default
    // photo uses a copy baked at that strength, so no page runs a screen-sized blur while
    // it is alive; a photo he picked is blurred live at the same radius.
    blurCustomBackground: Boolean = false,
    customBackgroundBlurRadius: Dp = AppBackdropBlur,
    // False when the surface is already painted behind this page, so the page does not
    // pay for the same photo and gradient twice on every frame. Everything else about
    // the surface, including the backdrop shared with the glass cards, stays the same.
    drawBackground: Boolean = true,
    // The page's own motion: the photo backdrop zooms 1.00 -> 1.05 with the page, the same
    // 5% the home uses. Read in the draw phase, so it never recomposes the page.
    zoomProgress: (() -> Float)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    // The app-wide backdrop is Ahmed's glass photo. A background picked by the user
    // replaces it on every screen that shares this surface.
    val defaultBackdrop = ImageBitmap.imageResource(R.drawable.bg_app)
    // The blurred copy is baked at build time and ships inside the APK, so no page runs a
    // screen-sized blur while it is alive. Same radius the old live blur used (9dp).
    val defaultBackdropBlurred = ImageBitmap.imageResource(R.drawable.bg_app_blur_unified)
    val backdrop: ImageBitmap = customBackground ?: defaultBackdrop
    val zoomModifier = if (zoomProgress == null) {
        Modifier
    } else {
        Modifier.graphicsLayer {
            val now = zoomProgress().coerceIn(0f, 1f)
            val zoom = 1f + 0.05f * now
            scaleX = zoom
            scaleY = zoom
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (drawBackground) {
                    Modifier.background(brush = BackdropBrush)
                } else {
                    Modifier
                }
            )
    ) {
        // The app's own photo uses the baked blurred asset. Only a photo the user picked
        // is blurred live, because it arrives at runtime and is used once.
        // A photo the user picked is blurred once, here, into a bitmap; the page then draws
        // that bitmap with no blur at all, so nothing re-rasterises while it moves.
        val bakedCustom = if (blurCustomBackground && customBackground != null) {
            remember(customBackground) {
                BackdropBlur.baked(customBackground, customBackgroundBlurRadius)
            }
        } else {
            null
        }
        val bgBitmap = if (blurCustomBackground && customBackground == null) {
            defaultBackdropBlurred
        } else {
            bakedCustom ?: backdrop
        }
        if (drawBackground) {
            // Always drawn: this is the background the page can never be without. It is drawn
            // in the draw phase rather than as an image node, so typing and scrolling never
            // re-lay it out - the same picture, the same centre crop, the same zoom, drawn
            // once per frame that actually needs it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        onDrawBehind {
                            val zoom = zoomProgress?.invoke()?.coerceIn(0f, 1f)
                                ?.let { 1f + 0.05f * it } ?: 1f
                            val scale = maxOf(
                                size.width / bgBitmap.width.toFloat(),
                                size.height / bgBitmap.height.toFloat()
                            ) * zoom
                            val drawnWidth = bgBitmap.width * scale
                            val drawnHeight = bgBitmap.height * scale
                            drawImage(
                                image = bgBitmap,
                                dstOffset = androidx.compose.ui.unit.IntOffset(
                                    ((size.width - drawnWidth) / 2f).roundToInt(),
                                    ((size.height - drawnHeight) / 2f).roundToInt()
                                ),
                                dstSize = androidx.compose.ui.unit.IntSize(
                                    drawnWidth.roundToInt(),
                                    drawnHeight.roundToInt()
                                ),
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.Low
                            )
                        }
                    }
            )
        }

        CompositionLocalProvider(
            LocalAppBackdrop provides backdrop,
            LocalAppBackdropBlurred provides bgBitmap
        ) {
            content()
        }
    }
}

/**
 * The surface a page paints under its content: the app's own photo already blurred, or the
 * photo the user picked, blurred once here and kept. It is a bitmap, never a live effect,
 * so it survives being drawn inside a layer that is being scaled or moved - which is what
 * a page does while it opens.
 */
@Composable
fun rememberBlurredPageSurface(
    custom: ImageBitmap?,
    radius: Dp = AppBackdropBlur
): ImageBitmap {
    val baked = ImageBitmap.imageResource(R.drawable.bg_app_blur_unified)
    return remember(custom, radius) {
        custom?.let { BackdropBlur.baked(it, radius) } ?: baked
    }
}

/**
 * Neutral translucent Liquid-Glass card (no blue tint, no flat white panel).
 * Intended for surfaces located in the top 40% frosted region.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    // Off for large cards: the sheen is drawn for a row's width, not the page's.
    sheen: Boolean = true,
    // Glass strength. 1 = full glass, 0 = no card at all: only the content stays
    // visible. Used for the home page's green-line/red-line scroll fade.
    glassAlpha: Float = 1f,
    // The full treatment the task rows and counters carry: the same glass body plus
    // the cyan rim, halo, inner hairline and top sheen, so pages read as one material.
    rimGlow: Boolean = false,
    // A surface that is itself a control (the home page's language and background
    // buttons): brighter glass and a lit cyan rim, the same weight as the row chevron.
    controlStyle: Boolean = false,
    // Real glass: the control keeps no fill of its own. It shows the backdrop through
    // it with only a faint white sheen at the top edge, so it reads as a pane lying on
    // the page instead of a smoked circle. The home page's two top buttons use it;
    // every other surface keeps the tinted glass.
    clearGlass: Boolean = false,
    // Off everywhere: a surface never carries a copy of the backdrop inside itself.
    // The glass is only its translucent fill and its rim, and whatever is behind the
    // surface shows through the fill by transparency instead of being pasted in. The
    // switch stays so a future surface can ask for the old pasted copy deliberately.
    showBackdrop: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val glass = glassAlpha.coerceIn(0f, 1f)
    val backdrop = LocalAppBackdrop.current
    Box(
        modifier = modifier
            .clip(shape)
    ) {
        // Layer 1 and 2: the backdrop, and the baked blurred copy of it. Drawn from the
        // same bitmap the page already has, so no blur runs here at any point.
        val blurredBackdrop = LocalAppBackdropBlurred.current
        if (showBackdrop && blurredBackdrop != null && glass > 0f) {
            Image(
                bitmap = blurredBackdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.55f * glass)
            )
        }
        if (rimGlow) {
            // Same body, rim, halo, hairline and sheen as the task rows and counters.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        // The same raised stack the controls carry, scaled up to a card:
                        // a lit top edge, the card's own glass body through the middle,
                        // and a dark bottom edge. The lift is painted inside the card's
                        // own outline, so the card reads raised with nothing at all
                        // drawn outside it.
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.30f * glass),
                            0.32f to Color(0xFF0C2230).copy(alpha = 0.32f * glass),
                            0.70f to Color(0xFF05121B).copy(alpha = 0.56f * glass),
                            1f to Color.Black.copy(alpha = 0.52f * glass)
                        )
                    )
            )
            GlassRimGlow(cornerRadius = cornerRadius, sheen = sheen)
        } else {
            if (controlStyle) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            if (clearGlass) {
                                // Light frost only: white, thin, top-lit, with no dark
                                // stop anywhere and no copy of the backdrop inside the
                                // control. It lifts the shape off the page just enough
                                // to read as a button and nothing more.
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.16f * glass),
                                        Color.White.copy(alpha = 0.10f * glass),
                                        Color.White.copy(alpha = 0.06f * glass)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.08f * glass),
                                        Color(0xFF0B1220).copy(alpha = 0.16f * glass)
                                    )
                                )
                            }
                        )
                        .border(
                            width = 1.25.dp,
                            color = Color(0xFF35D6F2).copy(alpha = 0.62f * glass),
                            shape = shape
                        )
                )
            } else {
                // Barely-there tint so the card reads as glass instead of a white panel.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.10f * glass),
                                    Color(0xFF0B1220).copy(alpha = 0.16f * glass),
                                    Color(0xFF0B1220).copy(alpha = 0.07f * glass)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.55f * glass),
                            shape = shape
                        )
                )
            }
        }

        content()
    }
}


/** كل فرش الحافة في مكان واحد: بتتبني مرة لكل لون، والرسم بيقراها. */
private data class GlassRimBrushes(
    val halo: Brush,
    val mid: Brush,
    val rim: Brush,
    val wide: Brush,
    val soft: Brush,
    val sheen: Brush,
    val hairline: Brush
)

/**
 * The brushes the rim is drawn with, built once per colour: a Brush allocated inside a
 * draw lambda is garbage on every frame these cards are on screen.
 */
@Composable
private fun rememberGlassRimBrushes(glow: Color): GlassRimBrushes {
    fun ring(alpha: Float) = Brush.horizontalGradient(
        colors = listOf(
            glow.copy(alpha = 0.95f * alpha),
            glow.copy(alpha = 0.30f * alpha),
            glow.copy(alpha = 0.55f * alpha),
            glow.copy(alpha = 0.30f * alpha),
            glow.copy(alpha = 0.95f * alpha)
        )
    )
    val halo = remember(glow) { ring(0.18f) }
    val mid = remember(glow) { ring(0.34f) }
    val rim = remember(glow) { ring(1f) }
    val wide = remember(glow) { ring(0.10f) }
    val soft = remember(glow) { ring(0.22f) }
    val sheen = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.55f),
                Color.Transparent
            )
        )
    }
    val hairline = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.30f)
            )
        )
    }
    return GlassRimBrushes(halo = halo, mid = mid, rim = rim, wide = wide, soft = soft, sheen = sheen, hairline = hairline)
}

/**
 * The glass rim shared by the task rows, the counters and the home cards: cyan halo,
 * tight glow, lit outline, inner white hairline, and the top sheen highlight.
 */
@Composable
fun BoxScope.GlassRimGlow(
    cornerRadius: Dp,
    // The top sheen: light on a row's width. On a card as wide as the page it stretches
    // into a long arc, so a big surface asks for the rim without it.
    sheen: Boolean = true,
    // Rim colour. Cyan everywhere by default; a control can carry its own status colour
    // while keeping exactly the same halo, outline, hairline and sheen.
    glow: Color = Color(0xFF35D6F2),
    // A small control (a dialog button) instead of a card. Same halo and the same lit
    // rim, but the rim is stroked inside the edge so it lands exactly on the fill's
    // curve, and the inner hairline and the sheen are left out: at this size a second
    // line reads as a second rectangle sitting inside the first one.
    // Pass a cornerRadius at or above half the height for a pill; it clamps to a
    // stadium instead of overshooting.
    compact: Boolean = false
) {
    // Glowing cyan rim: soft halo, tight glow, lit outline and inner hairline,
    // with the light pooling at both rounded ends.
    // The ring brushes and the top sheen are built once per colour, not once per draw:
    // a Brush allocation inside the draw lambda runs on every frame these cards are
    // on screen, and there are thirty-odd of them in the list.
    // الفرش بتتبني مرة واحدة لكل لون (مسؤولية واحدة، بره رسم الحواف نفسه).
    val brushes = rememberGlassRimBrushes(glow)

    // The rings and the sheen are built once per size instead of once per frame: a list
    // of these rows redraws on every scroll frame, and a Stroke (and a Path) allocated
    // inside a draw lambda is garbage on every one of those frames. Same geometry, same
    // pixels — only the allocation moved out of the draw.
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val radiusPx = cornerRadius.toPx()
                val w = size.width
                val h = size.height
                val radius = radiusPx.coerceAtMost(minOf(w, h) / 2f)
                val rings: List<Triple<Brush, Float, Float>> = if (compact) {
                    listOf(
                        Triple(brushes.halo, 3.0.dp.toPx(), 3.0.dp.toPx()),
                        Triple(brushes.mid, 1.5.dp.toPx(), 1.5.dp.toPx()),
                        Triple(brushes.rim, 1.25.dp.toPx(), 0.625.dp.toPx())
                    )
                } else {
                    listOf(
                        Triple(brushes.wide, 9.dp.toPx(), 1.dp.toPx()),
                        Triple(brushes.soft, 4.5.dp.toPx(), 1.dp.toPx()),
                        Triple(brushes.rim, 1.4.dp.toPx(), 1.dp.toPx()),
                        Triple(brushes.hairline, 0.9.dp.toPx(), 4.dp.toPx())
                    )
                }
                val strokes = rings.map { Stroke(width = it.second) }
                val rects = rings.map {
                    Pair(
                        Offset(it.third, it.third),
                        Size(w - it.third * 2, h - it.third * 2)
                    )
                }
                val corners = rings.map { CornerRadius(radius - it.third, radius - it.third) }
                onDrawBehind {
                    rings.forEachIndexed { i, ring ->
                        drawRoundRect(
                            brush = ring.first,
                            topLeft = rects[i].first,
                            size = rects[i].second,
                            cornerRadius = corners[i],
                            style = strokes[i]
                        )
                    }
                }
            }
    )

    // A control's lit top edge: one short highlight riding just inside the top rim,
    // fading out before it reaches either end, so the pill reads as raised glass
    // rather than a flat tint. Cards keep the full-width sheen below instead.
    if (compact) Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val r = minOf(w, h) / 2f
                val top = Path().apply {
                    moveTo(r * 0.55f, 2.2.dp.toPx())
                    quadraticTo(w * 0.5f, 0.9.dp.toPx(), w - r * 0.55f, 2.2.dp.toPx())
                }
                val stroke = Stroke(width = 1.1.dp.toPx())
                onDrawBehind { drawPath(path = top, brush = brushes.sheen, style = stroke) }
            }
    )

    if (!compact && sheen) Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val sheenPath = Path().apply {
                    moveTo(w * 0.06f, 1.5.dp.toPx())
                    quadraticTo(w * 0.5f, h * 0.16f, w * 0.94f, 1.5.dp.toPx())
                }
                val stroke = Stroke(width = 1.1.dp.toPx())
                onDrawBehind { drawPath(path = sheenPath, brush = brushes.sheen, style = stroke) }
            }
    )
}

/**
 * The blurred copy of a picked photo, baked once and kept.
 *
 * The bake used to run inside a `remember`, on the main thread, the first time a page
 * drew itself with a new photo. It is the same work either way; the difference is where
 * it happens. [prebake] runs it on a background dispatcher as soon as the photo is chosen,
 * so by the time a page asks for it the result is already here and the frame is not
 * delayed. The cache is keyed by the bitmap itself, so a stale photo can never be served.
 */
object BackdropBlur {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

    private fun key(source: ImageBitmap, radius: Dp) =
        System.identityHashCode(source).toString() + "@" + radius.value

    fun baked(source: ImageBitmap, radius: Dp): ImageBitmap {
        val k = key(source, radius)
        cache[k]?.let { return it }
        val out = bakeBlurredBitmap(source, radius)
        // One photo at a time: a new background drops the old blurred copy.
        cache.clear()
        cache[k] = out
        return out
    }

    /** Bakes on a background thread. The pages then find it already here. */
    suspend fun prebake(source: ImageBitmap, radius: Dp) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            baked(source, radius)
        }

    fun forget() = cache.clear()
}

/**
 * Blurs a bitmap once and hands back the result. The page draws the blurred bitmap, so a
 * picked photo costs nothing per frame. Downscale, blur through a RenderNode where the
 * platform has one, then upscale.
 */
private fun bakeBlurredBitmap(source: ImageBitmap, radius: Dp): ImageBitmap {
    val src = source.asAndroidBitmap()
    // KTX for the scaling and the new bitmap: the same two calls, one line each.
    val small = src.scale((src.width / 4).coerceAtLeast(1), (src.height / 4).coerceAtLeast(1))
    // The radius is in the downscaled bitmap's own pixels, so it is a quarter of what it
    // would be at full size: 9dp at a quarter of a 1080-wide photo is about 7px.
    val radiusPx = (radius.value * src.width / small.width.coerceAtLeast(1) / 2f).coerceAtLeast(2f)
    return runCatching {
        val node = RenderNode("backdrop-bake")
        node.setPosition(0, 0, small.width, small.height)
        node.setRenderEffect(RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP))
        val recording = node.beginRecording()
        recording.drawBitmap(small, 0f, 0f, null)
        node.endRecording()
        val out = androidx.core.graphics.createBitmap(small.width, small.height)
        val canvas = android.graphics.Canvas(out)
        canvas.drawRenderNode(node)
        out.asImageBitmap()
    }.onFailure {
        // A device that refuses the render node still gets a blurred backdrop: the same
        // downscaled bitmap through a plain box blur, which cannot fail. The failure is
        // written to the log, so a device that keeps falling back is visible instead of
        // being swallowed (Ahmed, ١٥ ديسمبر).
        android.util.Log.w("ManzoumaBlur", "render-node blur failed; using the box blur", it)
    }.getOrElse {
        boxBlur(small, radiusPx).asImageBitmap()
    }
}

/**
 * A plain separable box blur over a small bitmap. It is the fallback for the render-node
 * blur: slower in theory, but it runs once per chosen background on an image a quarter of
 * the screen, so it costs a few milliseconds and can never come back unblurred.
 */
private fun boxBlur(source: Bitmap, radiusPx: Float): Bitmap {
    val radius = radiusPx.toInt().coerceAtLeast(1)
    val w = source.width
    val h = source.height
    if (w <= 0 || h <= 0) return source
    val src = IntArray(w * h)
    source.getPixels(src, 0, w, 0, 0, w, h)
    val tmp = IntArray(w * h)
    val out = IntArray(w * h)
    val div = 2 * radius + 1
    // Horizontal pass.
    for (y in 0 until h) {
        var a = 0; var r = 0; var g = 0; var b = 0
        for (i in -radius..radius) {
            val p = src[y * w + i.coerceIn(0, w - 1)]
            a += (p ushr 24) and 0xFF; r += (p ushr 16) and 0xFF
            g += (p ushr 8) and 0xFF; b += p and 0xFF
        }
        for (x in 0 until w) {
            tmp[y * w + x] = ((a / div) shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
            val drop = src[y * w + (x - radius).coerceIn(0, w - 1)]
            val add = src[y * w + (x + radius + 1).coerceIn(0, w - 1)]
            a += ((add ushr 24) and 0xFF) - ((drop ushr 24) and 0xFF)
            r += ((add ushr 16) and 0xFF) - ((drop ushr 16) and 0xFF)
            g += ((add ushr 8) and 0xFF) - ((drop ushr 8) and 0xFF)
            b += (add and 0xFF) - (drop and 0xFF)
        }
    }
    // Vertical pass.
    for (x in 0 until w) {
        var a = 0; var r = 0; var g = 0; var b = 0
        for (i in -radius..radius) {
            val p = tmp[i.coerceIn(0, h - 1) * w + x]
            a += (p ushr 24) and 0xFF; r += (p ushr 16) and 0xFF
            g += (p ushr 8) and 0xFF; b += p and 0xFF
        }
        for (y in 0 until h) {
            out[y * w + x] = ((a / div) shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
            val drop = tmp[(y - radius).coerceIn(0, h - 1) * w + x]
            val add = tmp[(y + radius + 1).coerceIn(0, h - 1) * w + x]
            a += ((add ushr 24) and 0xFF) - ((drop ushr 24) and 0xFF)
            r += ((add ushr 16) and 0xFF) - ((drop ushr 16) and 0xFF)
            g += ((add ushr 8) and 0xFF) - ((drop ushr 8) and 0xFF)
            b += (add and 0xFF) - (drop and 0xFF)
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}
