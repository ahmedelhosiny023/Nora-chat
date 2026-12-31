package com.manzouma.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manzouma.app.ui.ChatSlice
import com.manzouma.app.ui.components.AppBackdropBlur
import com.manzouma.app.ui.components.ManzumaScreenBackdrop

/**
 * What the chat is drawn on: the picture he chose for this chat, or the app's own.
 *
 * The chat's own background is a plain photo, exactly as it is: no blur and no scrim over
 * it. Ahmed's call — it is a chat page, and the picture is his to choose. What blurs is the
 * scroll: the list dissolves under the header as it moves, the same behaviour the other
 * lists carry.
 */
@Composable
internal fun ChatBackdrop(
    uiState: ChatSlice,
    content: @Composable BoxScope.() -> Unit
) {
    ManzumaScreenBackdrop(
        strictSolidBelow40 = true,
        // The chat's own picture when he picked one there, the app's otherwise.
        customBackground = uiState.chatBackground ?: uiState.customBackground,
        blurCustomBackground = false,
        customBackgroundBlurRadius = AppBackdropBlur,
        content = content
    )
}

/**
 * The header's own band (Ahmed, ١٣ ديسمبر: «الفقاعة اللي ورا الهيدر مش مقروءة»): the thread
 * runs under the header by design, so a scrim in the page's own panel tone, solid at the
 * screen's edge and clear at the header's bottom, hides what is behind the title instead of
 * letting it cross the name and the photo.
 *
 * Deterministic: it is an alpha gradient, not a blur, so every render shows it.
 */
/**
 * The one tone every header band is drawn in. The chat and the pages added to it all read
 * it from here, so a change lands in one place instead of in each screen.
 */
internal val NoraBandTone = Color(0xFF0B1A24)

@Composable
internal fun BoxScope.HeaderBandScrim(headerHeight: Dp, tone: Color = NoraBandTone) {
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            // Its height is the header's own measured height, never a number in the code
            // (Ahmed, ١١:٠٢ م), plus a short tail so the edge is soft.
            .height(headerHeight + 48.dp)
            .background(
                Brush.verticalGradient(
                    // Glass, not a painted band (Ahmed, ١١:٠٣ م: «شبه زجاجي أخف»): the
                    // page's tone at 90%, then out. What is behind the header stays
                    // unreadable; the tone itself is lighter than before.
                    colorStops = arrayOf(
                        0.0f to tone.copy(alpha = 0.90f),
                        0.66f to tone.copy(alpha = 0.90f),
                        1.0f to tone.copy(alpha = 0.0f)
                    )
                )
            )
    )
}
