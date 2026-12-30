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

/** One thing she remembers, where it came from, and when. */
data class MemoryRow(
    val id: String,
    val text: String,
    val source: String,
    val whenText: String
)

/**
 * «الذاكرة»: what she keeps about him, in the open. Every line says where it came from, so
 * nothing is remembered behind his back, and every line can be deleted on the spot.
 */
@Composable
fun MemoryScreen(
    rows: List<MemoryRow>,
    language: AppLanguage = AppLanguage.AR,
    background: androidx.compose.ui.graphics.ImageBitmap? = null,
    onClose: () -> Unit = {},
    onDelete: (MemoryRow) -> Unit = {},
    // The Drive folder the same memory is copied into, and what to do when it is not set.
    driveFolder: String? = null,
    driveSyncedAt: Long? = null,
    // The copy on the server: no button, because there is nothing to press. It saves itself.
    cloudSavedAt: Long? = null,
    cloudSynced: Boolean = false,
    onPickDriveFolder: () -> Unit = {},
    onOpenDriveCopy: () -> Unit = {}
) {
    NoraPage(
        title = BiText("الذاكرة", "Memory").get(language),
        backLabel = BiText("رجوع", "Back").get(language),
        testTag = "memory_back",
        onClose = onClose,
        background = background
    ) {
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CloudCard(savedAt = cloudSavedAt, synced = cloudSynced, language = language)
            DriveCard(
                folder = driveFolder,
                syncedAt = driveSyncedAt,
                language = language,
                onPick = onPickDriveFolder,
                onOpen = onOpenDriveCopy
            )
            if (rows.isEmpty()) {
                Text(
                    text = BiText(
                        "لسه ما في شي محفوظ. قولي «احفظي» وبحفظ اللي بتقوليه.",
                        "Nothing kept yet. Tell her to save something and it stays."
                    ).get(language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
            rows.forEach { row ->
                MemoryCard(row = row, language = language, onDelete = { onDelete(row) })
            }
        }
    }
}

@Composable
private fun MemoryCard(row: MemoryRow, language: AppLanguage, onDelete: () -> Unit) {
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
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = row.source + " · " + row.whenText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
            // The app's own button, in the destructive colour: same shape, same press,
            // same label style as every other button in the program.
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

/**
 * The copy on the server, which is the one that survives a broken phone.
 *
 * It has no button on purpose: it saves itself after every change, so there is nothing to
 * press. The line says only whether it is written and when it was last written.
 */
@Composable
private fun CloudCard(savedAt: Long?, synced: Boolean, language: AppLanguage) {
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        sheen = false,
        rimGlow = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = BiText("نسخة على السيرفر", "Copy on the server").get(language),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = cloudLine(savedAt, synced, language),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.6f)
            )
        }
    }
}

/** «محفوظة · آخر تحديث ٢٨ ديسمبر، ٢:٤٠ م», or what it is waiting for. */
private fun cloudLine(savedAt: Long?, synced: Boolean, language: AppLanguage): String {
    if (!synced) {
        return BiText(
            "مش متوصلة — التغييرات على الموبايل بس لحد ما يرجع الاتصال",
            "Not connected — changes stay on the phone until the server answers"
        ).get(language)
    }
    val at = savedAt ?: return BiText(
        "بتتحفظ أول ما تضيفي حاجة",
        "Saves itself the moment you keep something"
    ).get(language)
    return BiText("محفوظة · آخر تحديث ", "Saved · last written ").get(language) +
        formatMoment(at, language)
}

/**
 * The copy in his own Drive: which folder it lives in, when it was last written, and the one
 * button that picks the folder. No account and no sign-in: the phone's own Drive app does the
 * writing, so this is a folder choice and nothing more.
 */
@Composable
private fun DriveCard(
    folder: String?,
    syncedAt: Long?,
    language: AppLanguage,
    onPick: () -> Unit,
    onOpen: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        sheen = false,
        rimGlow = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = BiText("نسخة على الدريف", "Copy in Drive").get(language),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = driveLine(folder, syncedAt, language),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.6f)
            )
            Spacer(Modifier.height(12.dp))
            // The full-width button of the app, with the corner a full-width button carries.
            TaskActionButton(
                label = if (folder == null) {
                    BiText("اختار فولدر الدريف", "Choose the Drive folder").get(language)
                } else {
                    BiText("غيّر فولدر الدريف", "Change the Drive folder").get(language)
                },
                accent = Color(0xFF35D6F2),
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onPick
            )
            // Once there is a folder, the copy itself opens in his Drive with one tap.
            if (folder != null) {
                Spacer(Modifier.height(8.dp))
                TaskActionButton(
                    label = BiText("افتحي النسخة على الدريف", "Open the Drive copy").get(language),
                    accent = Color(0xFF8BE28B),
                    cornerRadius = 24.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpen
                )
            }
        }
    }
}

/** «متوصلة · Nora · آخر تحديث ٢٨ ديسمبر، ٢:٤٠ م», or that no folder is chosen yet. */
private fun driveLine(folder: String?, syncedAt: Long?, language: AppLanguage): String {
    if (folder == null) {
        return BiText(
            "مش متوصلة — اختار فولدر في الدريف وبتتخزن النسخة فيه",
            "Not connected — choose a Drive folder to keep the copy in"
        ).get(language)
    }
    val head = BiText("متوصلة · ", "Connected · ").get(language) + folder
    val at = syncedAt?.let { formatMoment(it, language) } ?: return head
    return head + BiText(" · آخر تحديث ", " · last written ").get(language) + at
}

/** A day, a month and a time: «٢٨ ديسمبر، ٢:٣٤ م». */
internal fun formatMoment(at: Long, language: AppLanguage): String {
    val moment = java.time.Instant.ofEpochMilli(at)
        .atZone(java.util.TimeZone.getDefault().toZoneId())
    val months = if (language == AppLanguage.AR) {
        listOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
        )
    } else {
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }
    val hour24 = moment.hour
    val hour = if (hour24 % 12 == 0) 12 else hour24 % 12
    val minute = moment.minute.toString().padStart(2, '0')
    val arabic = language == AppLanguage.AR
    val day = if (arabic) arabicDigits(moment.dayOfMonth.toString()) else moment.dayOfMonth.toString()
    val clock = "$hour:$minute " + if (hour24 < 12) "ص" else "م"
    val clockText = if (arabic) arabicDigits(clock) else "$hour:$minute " + (if (hour24 < 12) "AM" else "PM")
    return day + " " + months[moment.monthValue - 1] + (if (arabic) "، " else ", ") + clockText
}

/** The same clock in Arabic-Indic digits, the way the chat writes its own times. */
private fun arabicDigits(text: String): String = buildString {
    text.forEach { character ->
        append(if (character in '0'..'9') ('٠'.code + (character - '0')).toChar() else character)
    }
}
