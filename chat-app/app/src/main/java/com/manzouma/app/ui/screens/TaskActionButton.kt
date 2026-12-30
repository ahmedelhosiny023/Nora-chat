package com.manzouma.app.ui.screens

// Lifted verbatim from the tasks page: the chat's confirm dialog uses this button, and the
// tasks page itself is not part of the standalone chat.

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.ui.components.GlassRimGlow
import com.manzouma.app.ui.components.springPressable
@Composable
internal fun TaskActionButton(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    // A fixed corner in dp. Zero keeps the button exactly as it always was (the ends are
    // half its height); a value gives the same body, rim and label as a rectangle with that
    // corner, so a narrow button is a rounded rectangle and not an oval.
    cornerRadius: androidx.compose.ui.unit.Dp = 0.dp,
    onBounds: (Rect) -> Unit = {},
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    // A pill by default: the ends are half the button's height, whatever height the label
    // gives it. A caller that asks for a corner gets the same body as a rounded rectangle.
    val shape = if (cornerRadius > 0.dp) RoundedCornerShape(cornerRadius) else RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            // The same raised body the dialog pills and the back button carry, in this
            // button's own colour: a lit top fading into the dark glass and going dark
            // at its own bottom edge. Its colour, size, label and place do not change.
            .background(
                Brush.verticalGradient(
                    0f to accent.copy(alpha = 0.20f),
                    0.45f to accent.copy(alpha = 0.10f),
                    0.78f to Color(0xFF0B1220).copy(alpha = 0.18f),
                    1f to Color.Black.copy(alpha = 0.26f)
                )
            )
            .springPressable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // Same halo bands, full-weight rim and lit top edge as the other controls.
        // The padding lives on the label, not on the Box: padding on the Box would
        // shrink the area matchParentSize draws in, and the rim would sit inside the
        // pill's edge with a lip of body showing outside it.
        GlassRimGlow(
            cornerRadius = if (cornerRadius > 0.dp) cornerRadius else 40.dp,
            glow = accent,
            compact = true
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = accent,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Clip,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 8.dp)
        )
    }
}
