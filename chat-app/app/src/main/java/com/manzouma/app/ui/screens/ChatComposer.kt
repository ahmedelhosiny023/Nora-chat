package com.manzouma.app.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.manzouma.app.chat.VoiceRecorder
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.ui.components.GlassRimGlow
import com.manzouma.app.ui.components.springPressable
import com.manzouma.app.ui.icons.LocalIcons
import com.manzouma.app.ui.theme.GlowSoftViolet

/**
 * The composer bar and the three things inside it, each its own function:
 *
 *  - [ComposerBar]          the row: attach circle, the glass capsule, the mic/send circle
 *  - [ComposerField]        the words he types, their placeholder and the 4096 counter
 *  - [RecordBar]            the note being recorded or waiting to be sent
 *  - [ComposerSendOrMic]    one circle, two states
 *
 * The page hands all of them one [ComposerWiring], so a bar never reaches back into the page.
 */
internal class ComposerInput(
    val text: MutableState<String>,
    val state: TextFieldState
)

internal class ComposerVoiceWiring(
    val state: ChatVoiceState,
    val recorder: VoiceRecorder,
    val progress: Float,
    val micPermission: ManagedActivityResultLauncher<String, Boolean>,
    val onTogglePlayback: () -> Unit,
    val onStopPlayback: () -> Unit,
    val onSeek: (Float) -> Unit
)

internal class ComposerWiring(
    val lang: AppLanguage,
    val input: ComposerInput,
    val voice: ComposerVoiceWiring,
    val interactions: ChatInteractions,
    val overlays: ChatOverlayFlags,
    val actions: ChatActions,
    val context: Context,
    // A picture sitting in the clipboard: the bar offers to take it as a file to send.
    val onPasteImage: (android.net.Uri) -> Unit
)

/** The composer row: the attach circle, the text capsule, the mic/send circle. */
@Composable
internal fun ComposerBar(w: ComposerWiring) {
    // بند ٥٥: صورة في الكليبورد تبقى ملف جاهز للإرسال، من غير ما يفتح المنتقي.
    // Read once when the bar appears: the offer is a pill, and it never takes the field's
    // own paste away from the text.
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    var pasted by remember { mutableStateOf<android.net.Uri?>(null) }
    LaunchedEffect(clipboard) {
        pasted = runCatching {
            val data = clipboard.getClipEntry()?.clipData
            val item = data?.takeIf { it.itemCount > 0 }?.getItemAt(0)
            val mime = data?.description?.let { d ->
                if (d.mimeTypeCount > 0) d.getMimeType(0) else ""
            }.orEmpty()
            if (mime.startsWith("image/")) item?.uri else null
        }.getOrNull()
    }
    // The two circles are the same glass sphere, and both stand proud of the capsule
    // above and below it, exactly like the reference.
    // Half the bar's 52dp height: a stadium, not a rounded rectangle.
    val capsuleShape = RoundedCornerShape(26.dp)
    Column {
        if (pasted != null) {
            ComposerPill(
                label = BiText("لصق صورة", "Paste photo").get(w.lang),
                accent = Color(0xFF35D6F2),
                tag = "chat_paste_image",
                onClick = {
                    pasted?.let { w.onPasteImage(it) }
                    pasted = null
                }
            )
        }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // The attach control: one circle, and from it the three real pickers.
            Box {
                ComposerGlassCircle(
                    // 40dp, the size the home page's top controls carry: the two
                    // composer circles were 8dp larger than every other control.
                    size = 40.dp,
                    onClick = { w.overlays.attachMenuOpen.value = true },
                    testTag = "chat_attach_button"
                ) {
                    Icon(
                        imageVector = LocalIcons.Add,
                        contentDescription = BiText("مرفقات", "Attach").get(w.lang),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            ComposerCapsule(w, capsuleShape)

            ComposerSendOrMic(w)
        }
    }
    }
}

/** The glass capsule: the words, or the note while one is being recorded. */
@Composable
private fun RowScope.ComposerCapsule(w: ComposerWiring, capsuleShape: RoundedCornerShape) {
    Box(
        modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 52.dp)
            // The same glass as the two circles beside it (Ahmed, ١:١٢ ص):
            // one fill for the three controls, not two different ones.
            .shadow(
                elevation = 6.dp,
                shape = capsuleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(capsuleShape)
            // تليجرام: شريط واحد مسطح، مش زجاج متدرّج.
            .background(Color(0xFF0B1220).copy(alpha = 0.96f))
    ) {
        GlassRimGlow(cornerRadius = 26.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // While a note is being recorded, or is recorded and waiting, the bar lives in
            // the text bar's own place — not above it and not below it (Ahmed).
            if (w.voice.state.recording.value || w.voice.state.pendingVoice.value != null) {
                RecordBar(w)
            } else {
                ComposerField(w)
            }
        }
    }
}

/** The words he types, their placeholder, and the counter that shows near the ceiling. */
@Composable
private fun RowScope.ComposerField(w: ComposerWiring) {
    Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.CenterStart
    ) {
        if (w.input.text.value.isEmpty()) {
            Text(
                text = BiText("اكتب لنورا", "Message Nora").get(w.lang),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.62f)
            )
        }
        BasicTextField(
            state = w.input.state,
            // ٤٠٩٦ حرف، زي تليجرام (بند ٥٧)، والعدّاد بيبان قرب الحد بدل ما يقطع
            // عليه الكتابة فجأة.
            lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
            cursorBrush = SolidColor(GlowSoftViolet),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_input_field")
        )
        // The counter appears only near the ceiling, so it never sits over an ordinary
        // message (بند ٥٧).
        if (w.input.text.value.length > 3500) {
            Text(
                text = "${w.input.text.value.length} / $MAX_MESSAGE_LENGTH",
                style = MaterialTheme.typography.labelSmall,
                color = if (w.input.text.value.length >= MAX_MESSAGE_LENGTH) {
                    Color(0xFFFFB4A9)
                } else {
                    Color.White.copy(alpha = 0.5f)
                },
                maxLines = 1,
                modifier = Modifier
                    .testTag("chat_input_counter")
            )
        }
    }
}

/**
 * The recording strip in the text bar's own place: ✕ to cancel, stop/play, the live wave,
 * and the seconds. شريط التسجيل زي أبلكيشن Instinct: كله أيقونات من غير كلام
 * (أحمد، ٨:٢٣ ص).
 */
@Composable
private fun RowScope.RecordBar(w: ComposerWiring) {
    val recording = w.voice.state.recording
    Row(
        modifier = Modifier
            .weight(1f)
            .testTag("chat_record_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ✕: the note goes, whether it is still recording or already waiting.
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .springPressable {
                    if (recording.value) {
                        recording.value = false
                        runCatching { w.voice.recorder.stopAndTake()?.delete() }
                            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:jumpTo failed", it) }
                    }
                    w.voice.onStopPlayback()
                    w.voice.state.pendingVoice.value?.let {
                        runCatching { it.delete() }.onFailure {
                            android.util.Log.w("Manzouma", "ChatPanel.kt: a guarded call failed", it)
                        }
                    }
                    w.voice.state.pendingVoice.value = null
                    w.voice.state.pendingVoiceMs.value = 0
                    w.voice.state.voiceLevels.clear()
                    w.voice.state.voicePosMs.intValue = 0
                }
                .testTag("chat_voice_cancel"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LocalIcons.Close,
                contentDescription = BiText("إلغاء", "Cancel").get(w.lang),
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(18.dp)
            )
        }
        // Stop while recording, play while the note waits.
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (recording.value) Color(0xFFE5484D)
                    else Color.White.copy(alpha = 0.92f)
                )
                .springPressable {
                    if (recording.value) {
                        recording.value = false
                        val ms = w.voice.recorder.elapsedMs()
                        val file = w.voice.recorder.stopAndTake()
                        if (file != null) {
                            w.voice.state.pendingVoice.value = file
                            w.voice.state.pendingVoiceMs.value = ms.toInt()
                        } else if (w.voice.recorder.lastStopFailed) {
                            w.voice.state.voiceFailed.value = true
                        }
                    } else {
                        w.voice.onTogglePlayback()
                    }
                }
                .testTag("chat_voice_stop_play"),
            contentAlignment = Alignment.Center
        ) {
            if (recording.value) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White)
                )
            } else {
                Icon(
                    imageVector = if (w.voice.state.voicePlaying.value) LocalIcons.Stop
                    else LocalIcons.PlayArrow,
                    contentDescription = BiText("تشغيل", "Play").get(w.lang),
                    tint = Color(0xFF0B1A24),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        VoiceWave(
            levels = w.voice.state.voiceLevels.toList(),
            progress = if (recording.value) 1f else w.voice.progress,
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .testTag("chat_voice_wave"),
            onSeek = if (recording.value) {
                null
            } else {
                { f -> w.voice.onSeek(f) }
            }
        )
        Text(
            text = clockLabel(
                if (recording.value) w.voice.state.recordSeconds.intValue else w.voice.state.voicePosMs.intValue / 1000
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 34.dp)
        )
    }
}

/**
 * One control, two states: a mic while the field is empty, the send arrow as soon as there
 * is something to send. While a note is recording or waiting, the control is the note's own
 * send, whatever words were typed before the mic was pressed (أحمد، ٨:٣٦ ص).
 */
@Composable
private fun ComposerSendOrMic(w: ComposerWiring) {
    // A reply is something to send by itself: answering a picture needs no words of its
    // own (Ahmed, ١٤ ديسمبر).
    val hasText = w.input.text.value.isNotBlank() ||
        w.interactions.stagedAttachment.value != null ||
        w.interactions.replyTo.value != null
    val idle = !w.voice.state.recording.value && w.voice.state.pendingVoice.value == null
    if (hasText && idle) {
        SendCircle(w)
    } else {
        Box { MicCircle(w) }
    }
}

/** Send: the words, the staged file, or the reply goes out; an edit keeps its place. */
@Composable
private fun SendCircle(w: ComposerWiring) {
    ComposerGlassCircle(
        size = 40.dp,
        onClick = {
            val text = w.input.text.value
            val staged = w.interactions.stagedAttachment.value
            val editing = w.interactions.editingId.value
            w.input.text.value = ""
            if (editing != null) {
                w.actions.onEditMessage(editing, text)
                w.interactions.editingId.value = null
                return@ComposerGlassCircle
            }
            val topic = w.interactions.openTopicId.value
            // A reply keeps its quote wherever it is sent from: a message sent inside a
            // topic used to drop the reply on the floor (Ahmed، ١٤ ديسمبر).
            when {
                staged != null -> w.actions.onSendAttachment(text, staged, w.interactions.replyTo.value?.id)
                w.interactions.replyTo.value != null -> w.actions.onSendMessage(text, w.interactions.replyTo.value?.id)
                topic != null -> w.actions.onSendInTopic(text, topic)
                else -> w.actions.onSendMessage(text, null)
            }
            w.interactions.replyTo.value = null
            w.interactions.stagedAttachment.value = null
        },
        testTag = "chat_send_button"
    ) {
        Icon(
            imageVector = LocalIcons.Send,
            contentDescription = BiText("إرسال", "Send").get(w.lang),
            // The cyan he chose, and the same cyan his own bubble's rim carries: it had
            // been turned white, which is the colour he saw change (Ahmed، ١٥ ديسمبر).
            tint = SEND_ARROW_COLOR,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * The mic records while his finger is down and stops the moment he lifts it: a hold, not a
 * tap (Ahmed). المايك في أبلكيشن Instinct: دوسة تبدّأ، دوسة توقّف، وبعدها إرسال أو إلغاء.
 * مفيش ضغط مستمر، مفيش قفل، مفيش سحب.
 */
@Composable
private fun MicCircle(w: ComposerWiring) {
    ComposerGlassCircle(
        size = 40.dp,
        onClick = {
            // الزرار المدوّر إرسال طول الوقت وهو بيسجل أو النوتة جاهزة (أحمد، ٨:٣٦ ص).
            // ضغطه وقت التسجيل = يوقف ويبعت.
            val ready = w.voice.state.pendingVoice.value
            if (ready != null && !w.voice.state.recording.value) {
                w.actions.onVoice(ready, w.voice.state.pendingVoiceMs.value.toLong())
                w.voice.state.pendingVoice.value = null
                w.voice.state.pendingVoiceMs.value = 0
                return@ComposerGlassCircle
            }
            if (w.voice.state.recording.value) {
                w.voice.state.recording.value = false
                val ms = w.voice.recorder.elapsedMs()
                val file = w.voice.recorder.stopAndTake()
                if (file != null) {
                    w.actions.onVoice(file, ms)
                } else if (w.voice.recorder.lastStopFailed) {
                    w.voice.state.voiceFailed.value = true
                }
            } else {
                val permitted = ContextCompat.checkSelfPermission(
                    w.context, android.Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!permitted) {
                    w.voice.micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                } else {
                    w.voice.state.pendingVoice.value?.let {
                        runCatching { it.delete() }.onFailure {
                            android.util.Log.w("Manzouma", "ChatPanel.kt: a guarded call failed", it)
                        }
                    }
                    w.voice.state.pendingVoice.value = null
                    w.voice.state.pendingVoiceMs.value = 0
                    w.voice.state.recording.value = w.voice.recorder.start()
                    w.voice.state.voiceFailed.value = !w.voice.state.recording.value
                }
            }
        },
        testTag = "chat_mic_button"
    ) {
        if (w.voice.state.recording.value || w.voice.state.pendingVoice.value != null) {
            // سهم إرسال رفيع مرسوم بخط (زي أبلكيشن Instinct): مش شيفرون تخين. رأس مفتوح،
            // خط ٢dp، نهايات مدوّرة.
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .size(22.dp)
                    .testTag("chat_voice_send_arrow")
            ) {
                val width = size.width
                val height = size.height
                val cx = width / 2f
                val topY = height * 0.16f
                val bottomY = height * 0.88f
                val head = width * 0.30f
                val stroke = 1.9.dp.toPx()
                val cap = androidx.compose.ui.graphics.StrokeCap.Round
                drawLine(
                    Color.White,
                    androidx.compose.ui.geometry.Offset(cx, bottomY),
                    androidx.compose.ui.geometry.Offset(cx, topY),
                    strokeWidth = stroke,
                    cap = cap
                )
                drawLine(
                    Color.White,
                    androidx.compose.ui.geometry.Offset(cx - head, topY + head),
                    androidx.compose.ui.geometry.Offset(cx, topY),
                    strokeWidth = stroke,
                    cap = cap
                )
                drawLine(
                    Color.White,
                    androidx.compose.ui.geometry.Offset(cx + head, topY + head),
                    androidx.compose.ui.geometry.Offset(cx, topY),
                    strokeWidth = stroke,
                    cap = cap
                )
            }
        } else {
            Icon(
                imageVector = LocalIcons.Mic,
                contentDescription = BiText("سجّل", "Tap to record").get(w.lang),
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
