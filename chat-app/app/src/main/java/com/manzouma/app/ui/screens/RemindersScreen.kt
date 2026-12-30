package com.manzouma.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.ui.components.LiquidGlassSurface

/** One reminder as the page draws it: what she is to say, and when. */
data class ReminderRow(
    val id: String,
    val text: String,
    val whenText: String,
    val done: Boolean = false
)

/**
 * «التذكيرات»: what the phone will bring back, soonest at the top.
 *
 * Every row is the words she will say and the time she will say them, and every row can be
 * removed on the spot. The page is the same shape as «الذاكرة»: the back row, the title under
 * it, and the cards.
 */
@Composable
fun RemindersScreen(
    rows: List<ReminderRow>,
    language: AppLanguage = AppLanguage.AR,
    background: androidx.compose.ui.graphics.ImageBitmap? = null,
    onClose: () -> Unit = {},
    onDelete: (ReminderRow) -> Unit = {}
) {
    NoraPage(
        title = BiText("التذكيرات", "Reminders").get(language),
        backLabel = BiText("رجوع", "Back").get(language),
        testTag = "reminders_back",
        onClose = onClose,
        background = background
    ) {
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (rows.isEmpty()) {
                Text(
                    text = BiText(
                        "ما في تذكيرات. قولي فكّرني بكرة الساعة ١٠ وبتتسجل هنا.",
                        "No reminders yet. Ask her to remind you and it lands here."
                    ).get(language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
            rows.forEach { row ->
                ReminderCard(row = row, language = language, onDelete = { onDelete(row) })
            }
        }
    }
}

@Composable
private fun ReminderCard(row: ReminderRow, language: AppLanguage, onDelete: () -> Unit) {
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        sheen = false,
        rimGlow = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (row.done) Color.White.copy(alpha = 0.55f) else Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (row.done) {
                        row.whenText + " · " + BiText("خلص", "Done").get(language)
                    } else {
                        row.whenText
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
            // The same button the memory page uses: same shape, same press, same label style.
            TaskActionButton(
                label = BiText("احذف", "Delete").get(language),
                accent = Color(0xFFFF6B6B),
                cornerRadius = 14.dp,
                modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 92.dp).padding(start = 12.dp),
                onClick = onDelete
            )
        }
    }
}
