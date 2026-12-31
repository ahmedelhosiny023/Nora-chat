package com.manzouma.app.ui.screens

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.ui.ChatSlice
import com.manzouma.app.ui.components.BackPill
import com.manzouma.app.ui.components.ManzumaScreenBackdrop
import com.manzouma.app.ui.components.springPressable
import com.manzouma.app.ui.components.statusBarBand

/** One subject of the chat: its title, when it was last spoken about, and its messages. */
data class ChatTopic(
    val id: String,
    val title: String,
    val lastLine: String,
    val date: String,
    val messages: List<ChatMessage>
)

/**
 * The chat read as subjects (Ahmed): every run of messages that belong together is one
 * topic with a title, the last thing said in it and the day it was last spoken about, so a
 * subject cannot get lost inside one long thread.
 *
 * A topic is cut where the conversation is: a gap of [gapMinutes] between two messages
 * starts a new one, and the first message of the run names it.
 */
fun chatTopics(
    messages: List<ChatMessage>,
    lang: AppLanguage
): List<ChatTopic> {
    if (messages.isEmpty()) return emptyList()
    // The thread is already threaded: every message names the topic it belongs to, and a
    // message that starts one names itself. So the list is the topics in the order they
    // were last spoken about, each with its root and every answer under it (Ahmed,
    // ١٤ ديسمبر).
    val grouped = linkedMapOf<String, MutableList<ChatMessage>>()
    // Messages with no explicit topic are the main conversation: one thread,
    // not a new topic per word (Ahmed). Its root is its first message.
    val mainTopicId = messages.firstOrNull { it.topicId == null }?.id
    messages.forEach { message ->
        val key = message.topicId ?: mainTopicId ?: message.id
        grouped.getOrPut(key) { mutableListOf() }.add(message)
    }
    return grouped.entries.map { (topicId, group) ->
        val root = group.firstOrNull { it.id == topicId } ?: group.first()
        val last = group.last()
        val title = root.text.get(lang).trim().take(46).ifBlank {
            when (root.attachment?.kind) {
                com.manzouma.app.data.ChatAttachmentKind.IMAGE ->
                    BiText("صورة", "Photo").get(lang)
                com.manzouma.app.data.ChatAttachmentKind.VIDEO ->
                    BiText("فيديو", "Video").get(lang)
                com.manzouma.app.data.ChatAttachmentKind.VOICE ->
                    BiText("رسالة صوتية", "Voice note").get(lang)
                com.manzouma.app.data.ChatAttachmentKind.FILE ->
                    BiText("ملف", "File").get(lang)
                null -> BiText("موضوع", "Topic").get(lang)
            }
        }
        ChatTopic(
            id = topicId,
            title = title,
            lastLine = last.text.get(lang).trim().take(60),
            date = last.timeLabel.get(lang),
            messages = group
        )
    }.reversed()
}


/**
 * «المواضيع»: the subjects of the chat as a list, and the messages of the one he opens.
 */
@Composable
fun TopicsScreen(
    uiState: ChatSlice,
    onClose: () -> Unit,
    onOpenMessage: (ChatMessage) -> Unit = {},
    progress: () -> Float = { 1f }
) {
    val lang = uiState.language
    val topics = remember(uiState.chatMessages, lang) { chatTopics(uiState.chatMessages, lang) }
    // The names he gave his topics, and the one being renamed right now (بند ٤٢).
    val context = androidx.compose.ui.platform.LocalContext.current
    // Both stores are read on the IO dispatcher instead of inside the composition: they are
    // two synchronous disk reads that ran before the first frame (review, ١٥ ديسمبر).
    var names by remember { mutableStateOf(emptyMap<String, String>()) }
    LaunchedEffect(context) {
        names = withContext(Dispatchers.IO) { com.manzouma.app.data.TopicNames.load(context) }
    }
    var renaming by remember { mutableStateOf<ChatTopic?>(null) }
    // مثبّت / مؤرشف / مكتوم (بند ٨٠).
    var flags by remember { mutableStateOf(com.manzouma.app.data.TopicFlags.Flags()) }
    LaunchedEffect(context) {
        flags = withContext(Dispatchers.IO) { com.manzouma.app.data.TopicFlags.load(context) }
    }
    var showArchived by remember { mutableStateOf(false) }
    // الـBasicTextField القديم بقى deprecated: الحقل بقى TextFieldState، والقيمة
    // بتتقرأ منه وقت الحفظ (ترحيل، ١٥ ديسمبر).
    val newName = androidx.compose.foundation.text.input.rememberTextFieldState("")
    val named = remember(topics, names) {
        topics.map { t -> if (names.containsKey(t.id)) t.copy(title = names.getValue(t.id)) else t }
    }
    // المثبّت فوق، والمؤرشف مخفي لحد ما يطلبه.
    val ordered = remember(named, flags, showArchived) {
        named
            .filter { showArchived || it.id !in flags.archived }
            .sortedByDescending { it.id in flags.pinned }
    }
    // The id of the open topic, not a copy of it: the page kept the ChatTopic it opened, so
    // a message that arrived while it was open never reached it (review, ١٥ ديسمبر).
    var openTopicId by remember { mutableStateOf<String?>(null) }
    val openTopic = ordered.firstOrNull { it.id == openTopicId }

    // The backdrop does not zoom: his word, 30 Dec - «شيليها خالص مش عايزها».
    ManzumaScreenBackdrop(strictSolidBelow40 = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // A tap on an empty spot stops here: it used to fall through to the chat
                // behind the page and start the mic under it (Ahmed). It is read as a
                // gesture of the page's own, so every row still takes its own tap;
                // consuming the events after the fact killed the rows' clicks, and a topic
                // could not be opened at all (Ahmed, ١٤ ديسمبر).
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            TopicsHeader(
                lang = lang,
                openTopic = openTopic,
                flags = flags,
                onBack = { if (openTopic != null) openTopicId = null else onClose() },
                onToggleFlag = { topic, kind ->
                    flags = com.manzouma.app.data.TopicFlags.toggle(context, kind, topic.id)
                },
                onRename = { topic ->
                    newName.setTextAndPlaceCursorAtEnd(names[topic.id].orEmpty())
                    renaming = topic
                }
            )

            val topic = openTopic
            if (topic == null) {
                TopicsList(
                    ordered = ordered,
                    flags = flags,
                    showArchived = showArchived,
                    lang = lang,
                    onToggleArchived = { showArchived = !showArchived },
                    onOpenTopic = { id -> openTopicId = id }
                )
            } else {
                TopicMessagesList(topic = topic, lang = lang, onOpenMessage = onOpenMessage)
            }

            // Naming a topic: a field with the name he wants, and two ways out (بند ٤٢).
            renaming?.let { opened ->
                TopicRenameSheet(
                    lang = lang,
                    newName = newName,
                    onSave = {
                        // An empty name is not a name: saving it wiped the title the topic
                        // had (review, ١٥ ديسمبر).
                        val trimmed = newName.text.toString().trim()
                        if (trimmed.isNotEmpty()) {
                            com.manzouma.app.data.TopicNames.rename(context, opened.id, trimmed)
                            names = com.manzouma.app.data.TopicNames.load(context)
                        }
                        renaming = null
                    },
                    onClose = { renaming = null }
                )
            }
        }
    }
}

/** Naming a topic: a field with the name he wants, and two ways out (بند ٤٢). */
@Composable
private fun TopicRenameSheet(
    lang: AppLanguage,
    newName: androidx.compose.foundation.text.input.TextFieldState,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { onClose() } }
            .testTag("topic_rename_sheet"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B1A24))
                .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(16.dp)
                .pointerInput(Unit) { detectTapGestures { } },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = BiText("اسم الموضوع", "Topic name").get(lang),
                style = MaterialTheme.typography.titleSmall,
                color = Color.White
            )
            androidx.compose.foundation.text.BasicTextField(
                state = newName,
                lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF35D6F2)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("topic_rename_field")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF35D6F2).copy(alpha = 0.20f))
                        .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .springPressable { onSave() }
                        .padding(vertical = 9.dp)
                        .testTag("topic_rename_save"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = BiText("احفظ", "Save").get(lang),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF35D6F2)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .springPressable { onClose() }
                        .padding(vertical = 9.dp)
                        .testTag("topic_rename_cancel"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = BiText("إلغاء", "Cancel").get(lang),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

/** The page's top line: back, the open topic's flags and «تسمية», and the title. */
@Composable
private fun TopicsHeader(
    lang: AppLanguage,
    openTopic: ChatTopic?,
    flags: com.manzouma.app.data.TopicFlags.Flags,
    onBack: () -> Unit,
    onToggleFlag: (ChatTopic, String) -> Unit,
    onRename: (ChatTopic) -> Unit
) {
    val density = LocalDensity.current
Box(
    modifier = Modifier
        .fillMaxWidth()
        .statusBarBand()
        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 0.dp)
) {
    // The pill's own width, measured: the title starts after it, so the two
    // can never sit on top of each other whatever the label or language is.
    var pillWidth by remember { mutableStateOf(0.dp) }
    // Back is on the right edge, with its arrow pointing right (Ahmed's rule).
    Box(modifier = Modifier.align(androidx.compose.ui.BiasAlignment(1f, -1f))) {
        BackPill(
            label = BiText("رجوع", "Back").get(lang),
            onClick = onBack,
            testTag = "topics_back",
            modifier = Modifier.onSizeChanged {
                pillWidth = with(density) { it.width.toDp() }
            }
        )
    }
    // «تسمية»: name this topic, from its own page (بند ٤٢).
    openTopic?.let { opened ->
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "pinned" to BiText("تثبيت", "Pin"),
                "archived" to BiText("أرشفة", "Archive"),
                "muted" to BiText("كتم", "Mute")
            ).forEach { (kind, label) ->
                val on = when (kind) {
                    "pinned" -> opened.id in flags.pinned
                    "archived" -> opened.id in flags.archived
                    else -> opened.id in flags.muted
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (on) Color(0xFF35D6F2).copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.06f)
                        )
                        .springPressable { onToggleFlag(opened, kind) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("topic_flag_$kind"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label.get(lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (on) Color(0xFF35D6F2)
                        else Color.White.copy(alpha = 0.75f)
                    )
                }
            }
            // «تسمية»: in the same row as the flags, after them, so the two
            // never sit on top of each other (review, ١٥ ديسمبر).
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .springPressable { onRename(opened) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("topics_rename"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = BiText("تسمية", "Name").get(lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
    // In Arabic the pill sits on the start (right) edge: the title takes the
    // room the pill leaves and is centred in what is left, so the two never
    // sit on top of each other (Ahmed).
    Box(
        modifier = Modifier
            .align(Alignment.Center)
            .fillMaxWidth()
            .padding(start = pillWidth + 10.dp, end = 10.dp)
    ) {
        Text(
            text = openTopic?.title
                ?: BiText("المواضيع", "Topics").get(lang),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("topics_title")
        )
    }
}
}

/** The open topic's own lines, each one a press away from the chat. */
@Composable
private fun TopicMessagesList(
    topic: ChatTopic,
    lang: AppLanguage,
    onOpenMessage: (ChatMessage) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("topic_messages")
    ) {
        items(topic.messages, key = { it.id }) { m ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (m.isFromNora) Color(0xFF3C434A).copy(alpha = 0.9f)
                        else Color(0xFF0C2230).copy(alpha = 0.9f)
                    )
                    .springPressable { onOpenMessage(m) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = m.text.get(lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = m.timeLabel.get(lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.5f)
                )
            }
        }
    }
}

/** The topics themselves, newest first, with the archived ones behind their own switch. */
@Composable
private fun TopicsList(
    ordered: List<ChatTopic>,
    flags: com.manzouma.app.data.TopicFlags.Flags,
    showArchived: Boolean,
    lang: AppLanguage,
    onToggleArchived: () -> Unit,
    onOpenTopic: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("topics_list")
    ) {
        // The archived topics are hidden from the list, so the list needs its
        // own way to show them again: without it the first archive made a
        // topic disappear for good (review, ١٥ ديسمبر).
        if (flags.archived.isNotEmpty()) {
            item(key = "archived_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(
                            1.dp,
                            Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(14.dp)
                        )
                        .springPressable { onToggleArchived() }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("topics_show_archived"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showArchived) {
                            BiText(
                                "إخفاء المؤرشف (${flags.archived.size})",
                                "Hide archived (${flags.archived.size})"
                            ).get(lang)
                        } else {
                            BiText(
                                "المؤرشف (${flags.archived.size})",
                                "Archived (${flags.archived.size})"
                            ).get(lang)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF35D6F2).copy(alpha = 0.9f)
                    )
                }
            }
        }
        items(ordered, key = { it.id }) { t ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0B1A24).copy(alpha = 0.8f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                    .springPressable { onOpenTopic(t.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("topic_row_${t.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = t.lastLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${t.messages.size} · ${t.date}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF35D6F2).copy(alpha = 0.8f)
                )
            }
        }
    }
}
