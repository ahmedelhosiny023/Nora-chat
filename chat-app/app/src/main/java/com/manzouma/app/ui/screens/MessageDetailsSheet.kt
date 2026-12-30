package com.manzouma.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatAttachmentKind
import com.manzouma.app.data.ChatMessage

/**
 * شاشة تفاصيل الرسالة: وقتها الكامل، حالتها، مين بعتها، ومعلومات المرفق — كل حاجة
 * التطبيق عارفها فعلًا عن الرسالة، من غير أي رقم مخترع.
 *
 * **الحالة صادقة:** الرسالة اللي هو بعتها مكتوب «اتبعتت» لأنها في المتجر على جهازه،
 * واللي من نورا مكتوب «واصلة» لأنها وصلت. مفيش «اتقريت» لحد ما يبقى فيه سيرفر بيقولها
 * (بند ٢ و٣ لسه على السيرفر).
 */
@Composable
internal fun MessageDetailsSheet(
    message: ChatMessage,
    lang: AppLanguage,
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
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("chat_message_details"),
            cornerRadius = 24.dp,
            rimGlow = true,
            sheen = false
        ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text(
                text = BiText("تفاصيل الرسالة", "Message details").get(lang),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                ),
                color = Color.White
            )
            Spacer(modifier = Modifier.padding(top = 10.dp))
            DetailRow(BiText("الوقت", "Time").get(lang), fullChatTime(message.sentAt, lang))
            DetailRow(
                BiText("من", "From").get(lang),
                if (message.isFromNora) BiText("نورا", "Nora").get(lang)
                else BiText("أنا", "Me").get(lang)
            )
            DetailRow(
                BiText("الحالة", "Status").get(lang),
                if (message.isFromNora) BiText("واصلة", "Received").get(lang)
                else BiText("اتبعتت", "Sent").get(lang)
            )
            message.forwardedFrom?.let { from ->
                DetailRow(BiText("محوّلة من", "Forwarded from").get(lang), from)
            }
            if (message.edited) {
                DetailRow(
                    BiText("عدد التعديلات", "Edit count").get(lang),
                    // The count, not the word: «اتعدلت مرة واحدة» / «٣ مرات».
                    when (message.editHistory.size) {
                        0 -> BiText("مرة واحدة", "Once").get(lang)
                        1 -> BiText("مرتين", "Twice").get(lang)
                        else -> BiText(
                            "${arabicDigits(message.editHistory.size)} مرات",
                            "${message.editHistory.size} times"
                        ).get(lang)
                    }
                )
            }
            message.topicId?.let { topic ->
                DetailRow(
                    BiText("الموضوع", "Topic").get(lang),
                    if (topic == message.id) BiText("رسالة أصلية", "Topic root").get(lang)
                    else BiText("رد جوه موضوع", "A reply in a topic").get(lang)
                )
            }
            attachmentLine(message)?.let { (label, value) ->
                DetailRow(label.get(lang), value.get(lang))
            }
            Spacer(modifier = Modifier.padding(top = 6.dp))
            Text(
                text = BiText("إغلاق", "Close").get(lang),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF35D6F2),
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("chat_message_details_close")
            )
        }
        }
    }
}

/** One line of the sheet: what it is on the right, its value on the left. */
@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.55f)
        )
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f)
        )
    }
}

/** The attachment's own facts, when the message carries one. */
private fun attachmentLine(message: ChatMessage): Pair<BiText, BiText>? {
    val a = message.attachment ?: message.attachments.firstOrNull() ?: return null
    val kind = when (a.kind) {
        ChatAttachmentKind.IMAGE -> BiText("صورة", "Photo")
        ChatAttachmentKind.VIDEO -> BiText("فيديو", "Video")
        ChatAttachmentKind.VOICE -> BiText("نوتة صوتية", "Voice note")
        else -> BiText("ملف", "File")
    }
    val name = a.displayName.ifBlank { a.path.substringAfterLast('/') }
    // الاسم والمدة بيتعزلوا عن بعض: من غير العزل كان اسم زي «نوتة.m4a» والمدة بيتقلبوا
    // في السطر العربي ويطلعوا «m4a · 0:04.نوتة». والمدة بأرقام عربية في الشيت العربي.
    return kind to BiText(
        attachmentLineText(name, a.durationMs, message.attachments.size, arabicDigitsWanted = true),
        attachmentLineText(name, a.durationMs, message.attachments.size, arabicDigitsWanted = false)
    )
}

/**
 * The message's whole time, the way the sheet writes it: the date, the month by name and the
 * hour with its minutes, in the language on screen.
 */
internal fun fullChatTime(sentAt: Long, lang: AppLanguage): String {
    if (sentAt <= 0L) return ""
    val zone = java.util.TimeZone.getDefault().toZoneId()
    val at = java.time.Instant.ofEpochMilli(sentAt).atZone(zone)
    val day = at.toLocalDate()
    val hour = at.hour
    val minute = at.minute
    val hh = hour.toString().padStart(2, '0')
    val mm = minute.toString().padStart(2, '0')
    return if (lang == AppLanguage.AR) {
        val h = if (hour % 12 == 0) 12 else hour % 12
        val suffix = if (hour < 12) "ص" else "م"
        "${arabicDigits(day.dayOfMonth)} ${ARABIC_MONTHS[day.monthValue - 1]} " +
            "${arabicDigits(day.year)} · ${arabicDigits(h)}:${arabicDigits(minute)} $suffix"
    } else {
        val month = day.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
        "${day.dayOfMonth} $month ${day.year} · $hh:$mm"
    }
}

/**
 * سطر المرفق: الاسم والمدة، كل واحد معزول عن التاني.
 *
 * من غير العزل، اسم زي «نوتة.m4a» والمدة بيتقلبوا في السطر العربي. والاسم بيتحط في
 * عزل LTR عشان يتقري زي ما هو مكتوب، والمدة بأرقام عربية في الشيت العربي.
 */
internal fun attachmentLineText(
    name: String,
    durationMs: Long,
    attachmentCount: Int,
    arabicDigitsWanted: Boolean
): String = buildString {
    if (name.isNotBlank()) append("\u2066").append(name).append("\u2069")
    if (durationMs > 0L) {
        if (isNotEmpty()) append(" · ")
        val clock = clockLabel((durationMs / 1000).toInt())
        append("\u2066")
            .append(if (arabicDigitsWanted) arabicDigitsIn(clock) else clock)
            .append("\u2069")
    }
    if (attachmentCount > 1) {
        if (isNotEmpty()) append(" · ")
        append("+${attachmentCount - 1}")
    }
}

/** ١٣, not 13: the sheet writes its numbers the way the rest of the app does. */
private fun arabicDigits(value: Int): String =
    value.toString().map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")

/** نفس الأرقام العربية، على نص فيه أرقام ونقطتين: «0:04» تبقى «٠:٠٤». */
private fun arabicDigitsIn(text: String): String =
    text.map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")

private val ARABIC_MONTHS = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
)
