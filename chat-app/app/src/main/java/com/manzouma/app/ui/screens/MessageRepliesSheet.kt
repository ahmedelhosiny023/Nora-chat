package com.manzouma.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import com.manzouma.app.ui.components.LiquidGlassSurface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.data.chatTimeLabel

/**
 * كل الردود على رسالة، في شيت واحد فوق الشات.
 *
 * The thread already draws the answers in place; this is the list you open when you want to
 * read them together — each one with who said it and when, and a press takes you to it in
 * the thread. Nothing is copied and nothing is hidden: it is the same messages, listed.
 */
@Composable
internal fun MessageRepliesSheet(
    message: ChatMessage,
    replies: List<ChatMessage>,
    lang: AppLanguage,
    now: Long,
    onOpen: (ChatMessage) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .zIndex(3f)
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(horizontal = 20.dp, vertical = 60.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("chat_replies_sheet"),
            cornerRadius = 24.dp,
            rimGlow = true,
            sheen = false
        ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = BiText("الردود", "Replies").get(lang) + " · " +
                    if (lang == AppLanguage.AR) arabicCount(replies.size)
                    else replies.size.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = Color.White
            )
            Text(
                text = message.text.get(lang).take(70),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
            )
            if (replies.isEmpty()) {
                Text(
                    text = BiText("مفيش ردود لسه", "No replies yet").get(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    itemsIndexed(replies, key = { _, reply -> reply.id }) { index, reply ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpen(reply) }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                                .testTag("chat_reply_row_${reply.id}")
                        ) {
                            Text(
                                text = reply.text.get(lang).ifBlank { "—" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = (if (reply.isFromNora) BiText("نورا", "Nora").get(lang)
                                else BiText("أنا", "Me").get(lang)) + " · " +
                                    chatTimeLabel(reply.sentAt, lang, now),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.5f)
                            )
                        }
                        // فاصل رفيع بين كل رد والتالي: التلات ردود كانت بتتقري كتلة واحدة.
                        if (index < replies.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .height(1.dp)
                                    .background(Color.White.copy(alpha = 0.10f))
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.padding(top = 4.dp))
            Text(
                text = BiText("إغلاق", "Close").get(lang),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF35D6F2),
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("chat_replies_close")
            )
        }
        }
    }
}

/** ٣, not 3: the sheet counts the way the rest of the app does. */
private fun arabicCount(value: Int): String =
    value.toString().map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
