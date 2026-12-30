package com.manzouma.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.ui.components.LiquidGlassSurface

/** Where one connection stands, in the four states the page has to show. */
enum class ConnectState {
    CONNECTED,
    WAITING_PASSWORD,
    NOT_CONNECTED,
    FAILED,
    NEEDS_SCOPE,
    /** The worker says this one cannot be linked right now, and why. */
    BLOCKED,
    /**
     * No open API worth using: it connects in the app's own browser with a saved profile.
     * The button opens the site and he signs in once there; after that the app works it.
     */
    BROWSER
}

/** One service, and the one line that says where it stands. */
data class ConnectionRow(
    val id: String,
    val name: String,
    val initial: String,
    val line: String,
    val state: ConnectState
)

/**
 * «الاتصالات»: he writes the account's name, the app hands him a secure link to put the
 * password in himself, and then it signs in by itself. If a route fails, the next one is
 * tried before anything comes back to him, and the line he reads says what happened.
 */
@Composable
fun ConnectionsScreen(
    rows: List<ConnectionRow>,
    language: AppLanguage = AppLanguage.AR,
    background: androidx.compose.ui.graphics.ImageBitmap? = null,
    onClose: () -> Unit = {},
    onConnect: (ConnectionRow) -> Unit = {},
    onOpenLink: (ConnectionRow) -> Unit = {},
    onPassSession: (ConnectionRow) -> Unit = {}
) {
    NoraPage(
        title = BiText("الاتصالات", "Connections").get(language),
        backLabel = BiText("رجوع", "Back").get(language),
        testTag = "connections_back",
        onClose = onClose,
        background = background
    ) {
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { row ->
                ConnectionCard(
                    row = row,
                    language = language,
                    onConnect = { onConnect(row) },
                    onOpenLink = { onOpenLink(row) },
                    onPassSession = { onPassSession(row) }
                )
            }
        }
    }
}

@Composable
private fun ConnectionCard(
    row: ConnectionRow,
    language: AppLanguage,
    onConnect: () -> Unit,
    onOpenLink: () -> Unit,
    onPassSession: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        sheen = false,
        rimGlow = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF38BDF8).copy(alpha = 0.9f), Color(0xFF6366F1).copy(alpha = 0.9f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = row.initial,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = row.line,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.66f)
                )
            }
            Spacer(Modifier.size(10.dp))
            when (row.state) {
                ConnectState.CONNECTED -> StatusDot(BiText("متصل", "Connected").get(language), Color(0xFF34D399))
                // One identity for all three: the app's own pill, its colour saying what
                // the action is. «متصل» above is a status, so it stays a line of text.
                ConnectState.WAITING_PASSWORD -> TaskActionButton(
                    label = BiText("افتح الرابط", "Open link").get(language),
                    accent = Color(0xFF35D6F2),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = onOpenLink
                )
                ConnectState.NOT_CONNECTED -> TaskActionButton(
                    label = BiText("اربط", "Connect").get(language),
                    accent = Color(0xFF7FE3A1),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = onConnect
                )
                // Blocked: the row still offers the same button, so a refusal can be retried
                // once the reason is gone, and the line carries the worker's own words.
                ConnectState.BLOCKED -> TaskActionButton(
                    label = BiText("اربط", "Connect").get(language),
                    accent = Color(0xFFFFC46B),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = onConnect
                )
                // Linked, but this service's scope was not approved: the same button, and the
                // same flow, which is what asks for the missing scope.
                ConnectState.NEEDS_SCOPE -> TaskActionButton(
                    label = BiText("اسمح", "Allow").get(language),
                    accent = Color(0xFF7FE3A1),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = onConnect
                )
                ConnectState.FAILED -> TaskActionButton(
                    label = BiText("مرّر الجلسة", "Pass session").get(language),
                    accent = Color(0xFFFFC46B),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = onPassSession
                )
                // No open API: the site opens in the app's own browser, he signs in once, and
                // the saved profile carries it from there.
                ConnectState.BROWSER -> TaskActionButton(
                    label = BiText("افتح الموقع", "Open site").get(language),
                    accent = Color(0xFF38BDF8),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = onConnect
                )
            }
        }
    }
}

@Composable
private fun StatusDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = color
        )
    }
}

