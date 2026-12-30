package com.manzouma.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.manzouma.app.data.InAppBrowser

/**
 * The browser, shown over the chat when he asks to see it.
 *
 * The chat stays the only screen: this is a layer that comes and goes, with its own small bar
 * so he can close it and go back to the conversation. The WebView underneath is the same one
 * the tools drive, so what he sees is exactly what she is working on — no second browser with
 * a second session.
 */
@Composable
fun BrowserLayer(visible: Boolean, onClose: () -> Unit) {
    if (!visible) return
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0F))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "المتصفح",
                color = Color(0xFFF2F2F7),
                fontSize = 15.sp
            )
            Text(
                text = "إغلاق",
                color = Color(0xFF5B8CFF),
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x225B8CFF))
                    .clickable { onClose() }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { InAppBrowser.of(context).view() }
            )
        }
    }
}
