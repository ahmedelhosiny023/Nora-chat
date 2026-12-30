package com.manzouma.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMessage

/** What the selection bar reads, and the three things it can do with the picked messages. */
internal class SelectionWiring(
    val lang: AppLanguage,
    val selected: MutableState<Set<String>>,
    val messages: List<ChatMessage>,
    val onCopy: (String) -> Unit,
    val onDeleteForMe: (String) -> Unit,
    val context: android.content.Context
)

/**
 * While messages are picked, the thread says how many and what can be done with them
 * (Ahmed, ١٤ ديسمبر). Nothing at all is drawn when nothing is picked.
 */
@Composable
internal fun SelectionBar(w: SelectionWiring) {
    if (w.selected.value.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
            .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("chat_selection_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "${w.selected.value.size} " + BiText("محدد", "selected").get(w.lang),
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF35D6F2)
        )
        Spacer(modifier = Modifier.weight(1f))
        ComposerPill(
            label = BiText("نسخ", "Copy").get(w.lang),
            accent = Color(0xFF35D6F2),
            tag = "chat_selection_copy",
            onClick = {
                val text = w.messages
                    .filter { it.id in w.selected.value && !it.deletedForAll }
                    .joinToString("\n") { it.text.get(w.lang) }
                w.onCopy(text)
                w.selected.value = emptySet()
            }
        )
        // «مشاركة»: the picked messages go out to another app as they are —
        // their words and their files — through the phone's own share sheet
        // (Ahmed: التحويل اتشال، المشاركة فضلت).
        ComposerPill(
            label = BiText("الكل", "All").get(w.lang),
            accent = Color(0xFF35D6F2),
            tag = "chat_selection_all",
            onClick = {
                w.selected.value = w.messages
                    .filter { !it.deletedForMe }
                    .map { it.id }
                    .toSet()
            }
        )
        ComposerPill(
            label = BiText("مشاركة", "Share").get(w.lang),
            accent = Color(0xFF8BE28B),
            tag = "chat_selection_share",
            onClick = {
                val picked = w.messages
                    .filter { it.id in w.selected.value && !it.deletedForAll }
                val words = picked.joinToString("\n") { it.text.get(w.lang) }
                val files = picked.mapNotNull { it.attachment?.path }
                    .filter { it.isNotBlank() }
                val ctx = w.context
                if (files.isEmpty()) {
                    com.manzouma.app.data.ShareKit.shareText(ctx, words)
                } else {
                    com.manzouma.app.data.ShareKit.shareFiles(ctx, files, words)
                }
                w.selected.value = emptySet()
            }
        )
        // One delete: for him alone. «حذف للجميع» is gone for good (Ahmed).
        ComposerPill(
            // One delete: «حذف», and it is his own view of the message. The
            // «for everyone» choice is gone (Ahmed, ١٥ ديسمبر).
            label = BiText("حذف", "Delete").get(w.lang),
            accent = Color(0xFFFF6B6B),
            tag = "chat_selection_delete",
            onClick = {
                w.selected.value.forEach { w.onDeleteForMe(it) }
                w.selected.value = emptySet()
            }
        )
        ComposerPill(
            label = BiText("إلغاء", "Cancel").get(w.lang),
            accent = Color.White.copy(alpha = 0.7f),
            tag = "chat_selection_cancel",
            onClick = { w.selected.value = emptySet() }
        )
    }
}
