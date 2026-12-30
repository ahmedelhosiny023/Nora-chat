package com.manzouma.app.ui.components

import com.manzouma.app.ui.icons.LocalIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manzouma.app.data.DepartmentIconKind
import com.manzouma.app.ui.theme.*

/**
 * Apple-style saturated 3D vector glyph rendered WITHOUT any enclosing tile or background card.
 * Uses multi-stop rich gradient masking, subtle drop glow, and crisp top specular tint.
 */
@Composable
fun Saturated3DGlyph(
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Soft volumetric colored glow behind the glyph itself (no tile!)
        // The glow's brush is built once per size instead of on every draw: the colour list
        // and the gradient were two allocations per frame per icon (review, ١٥ ديسمبر).
        val glow = androidx.compose.runtime.remember(topColor, bottomColor) { GlowCache() }
        Canvas(modifier = Modifier.matchParentSize()) {
            val brush = glow.brushFor(
                width = this.size.width,
                height = this.size.height,
                top = topColor,
                bottom = bottomColor
            )
            drawCircle(brush = brush)
        }

        // Main saturated gradient-masked glyph
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .size(size)
                // This layer is NOT decorative and stays: without it the glyph composites
                // wrong on the company page (a square block behind the icon instead of the
                // transparent circle). Verified in the harness with a before/after frame.
                .graphicsLayer(alpha = 0.99f)
                .drawWithCache {
                    val gradient = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            topColor,
                            bottomColor
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(this.size.width, this.size.height)
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = gradient, blendMode = BlendMode.SrcIn)
                    }
                }
        )
    }
}

@Composable
fun Department3DGlyph(
    kind: DepartmentIconKind,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val (icon, top, bottom) = when (kind) {
        DepartmentIconKind.EXECUTIVE -> Triple(LocalIcons.WorkspacePremium, Color(0xFFFDE047), Color(0xFFF59E0B))
        DepartmentIconKind.CREATIVE -> Triple(LocalIcons.AutoAwesome, Color(0xFFF472B6), Color(0xFF9333EA))
        DepartmentIconKind.SCRIPTING -> Triple(LocalIcons.EditNote, Color(0xFF38BDF8), Color(0xFF2563EB))
        DepartmentIconKind.EDITING -> Triple(LocalIcons.MovieCreation, Color(0xFFFB7185), Color(0xFFE11D48))
        DepartmentIconKind.DESIGN -> Triple(LocalIcons.Palette, Color(0xFFC084FC), Color(0xFF7C3AED))
        DepartmentIconKind.APPS -> Triple(LocalIcons.PhoneIphone, Color(0xFF60A5FA), Color(0xFF4F46E5))
        DepartmentIconKind.AI_AUTOMATION -> Triple(LocalIcons.Bolt, Color(0xFF34D399), Color(0xFF0284C7))
        DepartmentIconKind.PUBLISHING -> Triple(LocalIcons.RocketLaunch, Color(0xFFFF8A65), Color(0xFFEA580C))
        DepartmentIconKind.ANALYTICS -> Triple(LocalIcons.TrendingUp, Color(0xFF2DD4BF), Color(0xFF0D9488))
        DepartmentIconKind.SALES -> Triple(LocalIcons.Handshake, Color(0xFFFBBF24), Color(0xFFD97706))
        DepartmentIconKind.AUDIO -> Triple(LocalIcons.GraphicEq, Color(0xFFA78BFA), Color(0xFF6D28D9))
        DepartmentIconKind.QA -> Triple(LocalIcons.Verified, Color(0xFF4ADE80), Color(0xFF16A34A))
        DepartmentIconKind.RESEARCH -> Triple(LocalIcons.MenuBook, Color(0xFF93C5FD), Color(0xFF3B82F6))
    }

    Saturated3DGlyph(
        icon = icon,
        topColor = top,
        bottomColor = bottom,
        contentDescription = contentDescription,
        modifier = modifier,
        size = size
    )
}

/** Keeps the last glow gradient, keyed by the size it was built for. */
private class GlowCache {
    private var width = -1f
    private var height = -1f
    private var brush: Brush? = null
    private var colors: List<Color>? = null

    fun brushFor(width: Float, height: Float, top: Color, bottom: Color): Brush {
        val cached = brush
        val sameSize = this.width == width && this.height == height
        val reusable = cached != null && sameSize && colors != null
        if (reusable) {
            return cached
        }
        val list = colors ?: listOf(
            top.copy(alpha = 0.28f),
            bottom.copy(alpha = 0.10f),
            Color.Transparent
        ).also { colors = it }
        val built = Brush.radialGradient(
            colors = list,
            center = Offset(width * 0.5f, height * 0.55f),
            radius = minOf(width, height) * 0.72f
        )
        brush = built
        this.width = width
        this.height = height
        return built
    }
}
