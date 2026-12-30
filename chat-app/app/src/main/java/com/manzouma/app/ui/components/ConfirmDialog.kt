package com.manzouma.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.manzouma.app.ui.components.springPressable
import com.manzouma.app.ui.screens.TaskActionButton

/**
 * The app's one confirmation window.
 *
 * Ahmed: every confirmation in the app reads as one window — the task board's cancel and
 * delete windows are the reference, and anything that asks «متأكد؟» wears the same card,
 * the same two pills and the same wording rhythm. Values are the task window's own, copied
 * so the two can never drift: the same 28dp card, the same 12dp lift, the same gradient,
 * the same rim, the same two equal pills at the bottom.
 */
@Composable
fun ConfirmDialog(
    title: String,
    // A delete window carries no explanation: the title and the two buttons are the whole
    // of it (Ahmed). A window that needs a line still passes one.
    modifier: Modifier = Modifier,
    body: String = "",
    confirmLabel: String,
    cancelLabel: String,
    // The action's own colour: the task windows use the delete red for both of theirs.
    confirmColor: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmTag: String = "confirm_dialog_confirm_button",
    cancelTag: String = "confirm_dialog_cancel_button",
    cardTag: String = "confirm_dialog_card"
) {
    val cardAlpha = 1f
    val scrimAlpha = 0.55f * cardAlpha
    Box(
        modifier = modifier
            // Above the rows and the counters, which carry their own zIndex.
            .zIndex(3f)
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        val cardShape = RoundedCornerShape(28.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .graphicsLayer { alpha = cardAlpha }
                .shadow(
                    elevation = 12.dp,
                    shape = cardShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.04f),
                    spotColor = Color.Black.copy(alpha = 0.04f)
                )
                .clip(cardShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF0C2230), Color(0xFF05121B))
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag(cardTag)
        ) {
            GlassRimGlow(cornerRadius = 24.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    // The title is the whole message: bold, and centred in the card (Ahmed).
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                // No line, no gap: a window without a body keeps the title and the buttons
                // close together instead of leaving a hole.
                if (body.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        ),
                        color = Color.White.copy(alpha = 0.84f)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TaskActionButton(
                        label = confirmLabel,
                        accent = confirmColor,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(confirmTag),
                        onClick = onConfirm
                    )
                    TaskActionButton(
                        label = cancelLabel,
                        accent = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(cancelTag),
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}


/**
 * The back control every page carries: the same stadium pill, the same glass body, the
 * same lit rim and the same word under the same arrow as the tasks page and the dev file.
 * Ahmed's rule: a page is not «done» because it has a back button — it is done when its
 * back button is this one.
 */
/**
 * The back control, on the right edge of the page, whatever the layout direction is.
 *
 * Every page uses this instead of placing a pill itself: the placement is the rule, so it
 * cannot drift from page to page again.
 */
@Composable
fun BackRow(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.align(
                com.manzouma.app.ui.screens.PopupAnchor.on(right = true, bottom = false)
            )
        ) {
            content()
        }
    }
}

@Composable
fun BackPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "back_button"
) {
    Box(
        modifier = modifier
            .springPressable(onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.06f),
                    0.45f to Color(0xFF0B1220).copy(alpha = 0.06f),
                    0.80f to Color(0xFF0B1220).copy(alpha = 0.04f),
                    1f to Color.Black.copy(alpha = 0.22f)
                )
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        GlassRimGlow(cornerRadius = 40.dp, glow = Color(0xFF35D6F2), compact = true)
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // His rule (27 Dec, Nora Cinema): back is on the right and its arrow points
            // right, in every app and on every page. A mirrored icon follows the layout
            // direction, and this app's layout direction is not what it looks like, so the
            // arrow is a fixed right-pointing one and the pill is placed on the right edge
            // by [BackRow].
            androidx.compose.material3.Icon(
                imageVector = Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
        }
    }
}
