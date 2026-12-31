package com.manzouma.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.ui.components.BackRow
import com.manzouma.app.ui.components.AppBackdropBlur
import com.manzouma.app.ui.components.BackPill
import com.manzouma.app.ui.components.ManzumaScreenBackdrop
import com.manzouma.app.ui.components.statusBarBand

/**
 * The frame every page added to the chat shares: the app's own backdrop, the back circle
 * the other pages carry, and the title centred between two 44dp sides. Same materials and
 * measurements as the media page, so a new page reads as one of the app's pages.
 */
@Composable
internal fun NoraPage(
    title: String,
    backLabel: String,
    testTag: String,
    onClose: () -> Unit,
    // The app's one wallpaper, handed down from the same place the chat reads it. A page
    // never keeps a picture of its own.
    background: androidx.compose.ui.graphics.ImageBitmap? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    ManzumaScreenBackdrop(
        strictSolidBelow40 = true,
        customBackground = background,
        blurCustomBackground = true,
        customBackgroundBlurRadius = AppBackdropBlur
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        // The list is drawn first, then the band over it, then the header over the band:
        // the rows dissolve into the band and the title stays readable on top of it.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 150.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            content()
        }
        // Same fade level as the home/chat page (108dp header), raised a little (Ahmed).
        HeaderBandScrim(headerHeight = 108.dp)
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarBand()
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp)
            ) {
                BackRow { BackPill(label = backLabel, onClick = onClose, testTag = testTag) }
            }
            // The title sits under the back row, not beside it: clear space between the
            // two, and the content starts below both.
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp, start = 16.dp, end = 16.dp)
            )
        }
    }
}
}
