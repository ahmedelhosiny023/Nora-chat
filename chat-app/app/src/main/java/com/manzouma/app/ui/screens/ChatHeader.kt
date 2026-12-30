package com.manzouma.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.R
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.ui.components.springPressable
import com.manzouma.app.ui.components.statusBarBand

/** What the header reads and what it tells the page. */
internal class ChatHeaderWiring(
    val lang: AppLanguage,
    val overlays: ChatOverlayFlags,
    val onClose: () -> Unit,
    val onHeightPx: (Int) -> Unit
)

/**
 * The header, in three parts: her photo and name centred, the pages on the right, the three
 * dots on the left. There is no way out — the chat is the page. Laid out in a fixed RTL scope,
 * so right and left stay right and left in English too.
 */
@Composable
internal fun BoxScope.ChatThreadHeader(w: ChatHeaderWiring) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
Box(
    modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .onSizeChanged { w.onHeightPx(it.height) }
        // No coloured band: the header is the page itself. It stays at the top
        // and only reserves the status bar, exactly as the other pages do.
        .statusBarBand()
        // The row starts where the other pages' back button starts: 38dp puts
        // the 48dp controls at the same top edge as the pages that carry one.
        // Higher still (Ahmed, ١:١٧ ص): the whole header — the glass band, the
        // three controls, the photo and the name — moves up as one unit, so the
        // thread gets the room it was losing at the top.
        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 0.dp)
) {
    // The middle: her photo and her name, centred exactly where they were. Nothing about them
    // moves (Ahmed): the header changed around them, not under them.
    Row(
        modifier = Modifier.align(Alignment.TopCenter),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                // Her photo is the way into the media library (Ahmed): the
                // pictures, videos, voice notes, files and links of this chat.
                .springPressable { w.overlays.mediaOpen.value = true }
                .testTag("chat_nora_photo")
                .border(1.25.dp, Color(0xFF35D6F2).copy(alpha = 0.62f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.nora_portrait),
                contentDescription = BiText("نورا", "Nora").get(w.lang),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                    }
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = BiText("نورا", "Nora").get(w.lang),
            // The name under the photo opens the same thing the photo does.
            modifier = Modifier.springPressable { w.overlays.mediaOpen.value = true },
            // The body face, not the title face: the title face does not
            // shape Arabic here, and the name has to read as one word.
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 19.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl
            ),
            color = Color.White
        )
    }

    // The pages, on the right: the way into the places this app has besides the chat. The back
    // arrow is gone for good — there is no page behind the main page (Ahmed).
    ComposerGlassCircle(
        size = 40.dp,
        onClick = { w.overlays.pagesMenuOpen.value = true },
        testTag = "chat_pages_button",
        modifier = Modifier.align(Alignment.TopStart)
    ) {
        // Four rounded squares, drawn here rather than imported: the same weight as the three
        // dots on the other side, and no icon dependency.
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.92f))
                        )
                    }
                }
            }
        }
    }

    // The three dots, on the left: the same circle. They open a menu of two —
    // the chat's own background, and clearing the chat (Ahmed).
    ComposerGlassCircle(
        size = 40.dp,
        onClick = { w.overlays.headerMenuOpen.value = true },
        testTag = "chat_background_button",
        modifier = Modifier
            .align(Alignment.TopEnd)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                )
            }
        }
    }
}

}
}
