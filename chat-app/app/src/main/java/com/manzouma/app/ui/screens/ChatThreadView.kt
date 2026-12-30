package com.manzouma.app.ui.screens

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.ui.components.blockTouchesWhile
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.manzouma.app.data.BiText
import com.manzouma.app.ui.components.rememberDecayFling
import com.manzouma.app.ui.components.springPressable
import com.manzouma.app.ui.components.topDissolveMask
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp

/**
 * The thread itself: the rows, the band under the header, the pinned strip, the two bars,
 * the open topic, and the composer at the bottom. It reads everything from [ChatPageState]
 * and writes nothing back except through the state it is handed.
 */
@Composable
internal fun ChatThreadView(s: ChatPageState) {
    val uiState = s.uiState
    val actions = s.actions
    val mediaStore = s.mediaStore
    val overlays = s.overlays
    val interactions = s.interactions
    val voice = s.voice
    val pageScope = s.pageScope
    val lang = s.lang
    val reactions = s.reactions
    val context = s.context
    val draft = s.draft
    var inputText by draft.text
    val recorder = s.recorder
    val voiceControls = s.voiceControls
    val voiceProgress = s.voiceProgress
    val micPermission = s.micPermission
    val micDenied = s.micDenied.value
    val now = s.now
    val listState = s.listState
    val visibleForThread = s.visibleForThread
    var composerHeightPx by s.composerHeight
    var threadSettled by s.threadSettled
    val firstNewId = s.firstNewId
    val newCount = s.newCount
    val shareContext = s.shareContext
    val jumpTo = s.jumpTo
    val copyText = s.copyText
    var fullHeightPx by s.fullHeight
    var menuFor by s.menuFor
    val density = s.density
    val redLineTopDp = s.redLineTopDp
    val fadeBandDp = s.fadeBandDp
    var redLineHeightPx by s.redLineHeight
    Column(
        modifier = Modifier
            .fillMaxSize()
            .blockTouchesWhile(overlays.mediaOpen.value || overlays.searchOpen.value || overlays.confirmClearChat.value || overlays.topicsOpen.value)
            .onSizeChanged { fullHeightPx = it.height }
    ) {
        ChatThreadArea(s)
        ChatComposerArea(s)
    }
}


@Composable
private fun ColumnScope.ChatThreadArea(s: ChatPageState) {
    val uiState = s.uiState
    val actions = s.actions
    val overlays = s.overlays
    val interactions = s.interactions
    val lang = s.lang
    val reactions = s.reactions
    val now = s.now
    val listState = s.listState
    val visibleForThread = s.visibleForThread
    // One reversed view for the whole list: it used to be made again inside every row
    // (١٧ ديسمبر).
    val shown = remember(visibleForThread) { visibleForThread.asReversed() }
    val firstNewId = s.firstNewId
    val newCount = s.newCount
    val jumpTo = s.jumpTo
    val copyText = s.copyText
    var fullHeightPx by s.fullHeight
    var menuFor by s.menuFor
    val redLineTopDp = s.redLineTopDp
    val fadeBandDp = s.fadeBandDp
    var redLineHeightPx by s.redLineHeight
    var inputText by s.draft.text
    // The thread's own width, measured once here instead of inside every row: a bubble
    // used to take 78% of it from a BoxWithConstraints of its own, and that is a
    // subcomposition per row (١٧ ديسمبر).
    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .pointerInput(Unit) {
                // A tap on the thread closes whatever was open on it: the picker,
                // and the words he was picking apart (بند ٢٢).
                detectTapGestures {
                    interactions.dismissPickers.value++
                    interactions.selectTextId.value = null
                }
            }
            ) {
            // The list pads 16dp on each side, so a row is that much narrower than the box.
            val rowWidth = maxWidth - 32.dp
            val rowScope = ThreadRowScope(
                uiState = uiState,
                reactions = reactions,
                lang = lang,
                now = now,
                nowProvider = s.nowProvider,
                rowWidth = rowWidth,
                fullHeightPx = fullHeightPx,
                visibleForThread = visibleForThread,
                listState = listState,
                redLineTopDp = redLineTopDp,
                interactions = interactions,
                overlays = overlays,
                hooks = ThreadRowHooks(
                    onOpenMenu = { m, where -> menuFor = m to where },
                    onOpenQuoted = { target -> jumpTo(target) },
                    onCopy = { text -> copyText(text) },
                    onEdit = { m ->
                        interactions.editingId.value = m.id
                        inputText = m.text.get(lang)
                    },
                    onDeleteForMe = { m ->
                        interactions.undoMessage.value = m
                        actions.onDeleteForMe(m.id)
                    },
                    onDismissMenu = { menuFor = null },
                    onForward = { m -> actions.onForwardMessage(m) },
                    onDetails = { m -> interactions.detailsFor.value = m },
                    onRetryCloud = { m -> actions.onRetryCloud(m) },
                    onStar = { m ->
                        interactions.starred.value =
                            com.manzouma.app.data.StarStore.toggle(s.context, m.id)
                    }
                )
            )

            LazyColumn(
                state = listState,
                flingBehavior = rememberDecayFling(),
                modifier = Modifier
                    .fillMaxSize()
                    // One dissolve, on the list's own top edge (Ahmed, ١٣ ديسمبر): the
                    // header's clearance moved into the content padding, so the mask starts
                    // at the screen's edge and the first message fades out whole instead of
                    // being cut on a hard line under the header.
                    // The band is the header's own height, measured; 138dp is that height before the
                    // first measure (status bar + 38 + 40 + 4 + the name + 6), so the very
                    // first frame already dissolves under the header instead of cutting.
                    .topDissolveMask(listState, if (redLineTopDp > 0.dp) redLineTopDp else 138.dp)
                    .clipToBounds(),
                // Reversed layout: the thread is anchored at its end, so the newest
                // message sits at the bottom edge of the list with nothing to scroll.
                reverseLayout = true,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    // Padding is physical, not reversed: `top` is the top of the screen and
                    // `bottom` is the bottom. With the band on the bottom the thread sat
                    // high with a band of empty glass above the composer and a single
                    // message fell off the top of the page entirely (found in a still,
                    // ١٤ ديسمبر). The band belongs at the top, where the header dissolves
                    // the thread, and a small gap at the bottom clears the composer.
                    top = fadeBandDp + 6.dp,
                    bottom = 24.dp
                ),
                // Packed at the end, not at the start: with reverseLayout the list's
                // start is the top, so plain spacing left a short thread hanging at the
                // top of the page with the room under it empty (Ahmed, ١٤ ديسمبر).
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom)
            ) {
                // What he deleted for himself is not in his thread: the list is built from
                // the messages that are still his to see (Ahmed, ١٤ ديسمبر), reversed once
                // above.
                // The thread is its topics: a message that answers nothing is a topic of
                // its own, and its answers live inside it, not as lines beside it.
                // الشات العام بيعرض كل الرسايل زي تليجرام. المواضيع طبقة تصفح: تفتحها
                // تشوف اللي جواها، لكن مش بتخفي حاجة من الشات نفسه.
                itemsIndexed(
                    shown,
                    key = { _, m -> m.id },
                    // A day of its own gets a line before it, and the row is the bubble's
                    // own (Ahmed, بند ٢١). The key is the message, so the line travels with
                    // the first message of its day.
                    contentType = { _, _ -> "bubble" }
                ) { index, msg ->
                    val older = shown.getOrNull(index + 1)
                    ThreadMessage(
                        msg = msg,
                        index = index,
                        older = older,
                        firstNewId = firstNewId,
                        newCount = newCount,
                        scope = rowScope
                    )
                }
            }

            // The header's own band: the page's tone solid at the edge and clear at the
            // header's bottom, so the thread never crosses the name and the photo.
            HeaderBandScrim(headerHeight = if (redLineTopDp > 0.dp) redLineTopDp else 108.dp)

            // The header, in three parts: her photo with the name under it in the middle,
            // the way out on the right, and the background picker on the left. Laid out in
            // a fixed RTL scope, so right and left stay right and left in English too.
            ChatThreadHeader(
                w = ChatHeaderWiring(
                    lang = lang,
                    overlays = overlays,
                    onClose = actions.onClose,
                    onHeightPx = { h -> redLineHeightPx = h }
                )
            )

            }

            // The composer takes its own room at the bottom, so the last message always
            // ends above it and never runs under the pill.
}

@Composable
private fun ColumnScope.ChatThreadNotices(s: ChatPageState) {
    val uiState = s.uiState
    val actions = s.actions
    val interactions = s.interactions
    val lang = s.lang
    val context = s.context
    val shareContext = s.shareContext
    val copyText = s.copyText
            interactions.openTopicId.value?.let { id ->
                val root = uiState.chatMessages.firstOrNull { it.topic == id }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
                        .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("chat_open_topic"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .springPressable { interactions.openTopicId.value = null }
                            .testTag("chat_topic_back"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = BiText("رجوع", "Back").get(lang),
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = root?.text?.get(lang)?.take(46).orEmpty()
                            .ifBlank { BiText("موضوع", "Topic").get(lang) },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // While messages are picked, the thread says how many and what can be done
            // with them (Ahmed, ١٤ ديسمبر).
            SelectionBar(
                w = SelectionWiring(
                    lang = lang,
                    selected = interactions.selectedIds,
                    messages = uiState.chatMessages,
                    onCopy = { text -> copyText(text) },
                    onDeleteForMe = { id -> actions.onDeleteForMe(id) },
                    context = shareContext
                )
            )
            // «بيتبعت…»: how far the file he just picked has got, with the share of it that
            // has been written (بند ٣٦).
            uiState.mediaProgress?.let { done ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
                        .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("chat_media_progress"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = BiText("بيتبعت", "Sending").get(lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(done.coerceIn(0f, 1f))
                                .height(4.dp)
                                .background(Color(0xFF35D6F2))
                        )
                    }
                    Text(
                        text = "${(done.coerceIn(0f, 1f) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF35D6F2),
                        maxLines = 1
                    )
                }
            }
            // فشل التسجيل بيتقال مش بيسكت: من غير كده صباعه بيتشال ومفيش حاجة بتحصل.
}

@Composable
private fun ColumnScope.ChatVoiceNotices(s: ChatPageState) {
    val voice = s.voice
    val lang = s.lang
    val context = s.context
    val micDenied = s.micDenied.value
    val jumpTo = s.jumpTo
    if (voice.voiceFailed.value) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
                .border(1.dp, Color(0xFFFFB4A9).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("chat_voice_failed"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = BiText(
                    "مقدرتش أسجّل — الميك مش راضي يفتح. جرّب تاني.",
                    "Could not record — the mic would not open. Try again."
                ).get(lang),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.weight(1f)
            )
            ComposerPill(
                label = BiText("تمام", "OK").get(lang),
                accent = Color(0xFF35D6F2),
                tag = "chat_voice_failed_ok",
                onClick = { voice.voiceFailed.value = false }
            )
        }
    }
            // «المايك مرفوض»: what happened, and the button that opens the app's settings.
            if (micDenied) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
                        .border(
                            1.dp,
                            Color(0xFFFFB4A9).copy(alpha = 0.45f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("chat_mic_denied"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = BiText(
                            "المايك مرفوض — من غير الإذن مفيش تسجيل",
                            "The mic is blocked — no permission, no voice.recording.value"
                        ).get(lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f)
                    )
                    ComposerPill(
                        label = BiText("الإعدادات", "Settings").get(lang),
                        accent = Color(0xFF35D6F2),
                        tag = "chat_mic_settings",
                        onClick = {
                            s.micDenied.value = false
                            runCatching {
                                val intent = android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.fromParts("package", context.packageName, null)
                                )
                                context.startActivity(intent)
                            }
                            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:jumpTo failed", it) }
                        }
                    )
                }
            }
            // شريط المثبتات فوق الشات (المرحلة ٤ بند ٢).
}

@Composable
private fun ColumnScope.ChatPinnedAndBanner(s: ChatPageState) {
    val uiState = s.uiState
    val overlays = s.overlays
    val lang = s.lang
    val context = s.context
            val pinnedMessage = uiState.chatMessages.lastOrNull { it.id in overlays.pins.value }
            if (pinnedMessage != null) {
                ChatPinStrip(
                    message = pinnedMessage,
                    pinCount = overlays.pins.value.size,
                    lang = lang,
                    onUnpin = {
                        com.manzouma.app.data.PinnedMessages.toggle(context, pinnedMessage.id)
                        overlays.pins.value = com.manzouma.app.data.PinnedMessages.load(context)
                    }
                )
            }
            // الشريط الخفيف (بند ٨٥).
            overlays.banner.value?.let { text ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
                        .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("chat_banner"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
            // زر النزول لآخر الشات، وعدّاد اللي وصل وهو فوق (بند ٢٤).
}

@Composable
private fun ColumnScope.ChatJumpToNew(s: ChatPageState) {
    val uiState = s.uiState
    val pageScope = s.pageScope
    val listState = s.listState
            val atEndNow by remember {
                androidx.compose.runtime.derivedStateOf { listState.firstVisibleItemIndex <= 1 }
            }
            var unseenCount by remember { mutableIntStateOf(0) }
            var lastSeenSize by remember { mutableIntStateOf(uiState.chatMessages.size) }
            LaunchedEffect(uiState.chatMessages.size, atEndNow) {
                val size = uiState.chatMessages.size
                if (atEndNow) {
                    unseenCount = 0
                } else if (size > lastSeenSize) {
                    unseenCount += size - lastSeenSize
                }
                lastSeenSize = size
            }
            if (!atEndNow) {
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 4.dp, bottom = 6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B1A24).copy(alpha = 0.92f))
                        .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.45f), CircleShape)
                        .springPressable {
                            pageScope.launch { listState.animateScrollToItem(0) }
                            unseenCount = 0
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("chat_scroll_to_end"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "⌄",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF35D6F2)
                    )
                    if (unseenCount > 0) {
                        Text(
                            text = if (unseenCount > 99) "+99" else unseenCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF35D6F2).copy(alpha = 0.35f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                .testTag("chat_unseen_count")
                        )
                    }
                }
            }
            // «اتحذفت · تراجع»: five seconds to bring it back (Ahmed, بند ٢٦).
}

@Composable
private fun ColumnScope.ChatComposerStack(s: ChatPageState) {
    val actions = s.actions
    val overlays = s.overlays
    val interactions = s.interactions
    val voice = s.voice
    val pageScope = s.pageScope
    val lang = s.lang
    val context = s.context
    val draft = s.draft
    val recorder = s.recorder
    val voiceControls = s.voiceControls
    val voiceProgress = s.voiceProgress
    val micPermission = s.micPermission
    val listState = s.listState
    val visibleForThread = s.visibleForThread
            interactions.undoMessage.value?.let { undone ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
                        .border(
                            1.dp,
                            Color(0xFFFFB4A9).copy(alpha = 0.45f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("chat_undo_bar"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = BiText("اتحذفت", "Deleted").get(lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    ComposerPill(
                        label = BiText("تراجع", "Undo").get(lang),
                        accent = Color(0xFF35D6F2),
                        tag = "chat_undo",
                        onClick = {
                            actions.onRestoreMessage(undone)
                            interactions.undoMessage.value = null
                        }
                    )
                }
            }
            ReplyStrip(
                quoted = interactions.replyTo.value,
                staged = interactions.stagedAttachment.value,
                lang = lang,
                onCancel = {
                    interactions.replyTo.value = null
                    interactions.stagedAttachment.value = null
                },
                onJump = {
                    val id = interactions.replyTo.value?.id
                    if (id != null) {
                        overlays.highlightId.value = id
                        val index = visibleForThread.indexOfFirst { it.id == id }
                        if (index >= 0) {
                            pageScope.launch {
                                listState.animateScrollToItem(
                                    com.manzouma.app.data.reversedIndex(visibleForThread.size, index)
                                )
                            }
                        }
                    }
                }
            )
            // The composer row: the attach circle, the text capsule, the mic/send circle.
            // The two circles are the same glass sphere, and both stand proud of the
            // capsule above and below it, exactly like the reference.
            // Half the bar's 52dp height: a stadium, not a rounded rectangle.
            ComposerBar(
                w = ComposerWiring(
                    lang = lang,
                    input = ComposerInput(text = draft.text, state = draft.state),
                    voice = ComposerVoiceWiring(
                        state = voice,
                        recorder = recorder,
                        progress = voiceProgress,
                        micPermission = micPermission,
                        onTogglePlayback = { voiceControls.toggle() },
                        onStopPlayback = { voiceControls.stop() },
                        onSeek = { f -> voiceControls.seek(f) }
                    ),
                    interactions = interactions,
                    overlays = overlays,
                    actions = actions,
                    context = context,
                    onPasteImage = { uri -> actions.onAttach(uri) }
                )
            )
}

@Composable
private fun ColumnScope.ChatComposerArea(s: ChatPageState) {
    var composerHeightPx by s.composerHeight
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // The keyboard and the navigation bar are one inset here: the composer
            // sits on the keyboard when it is open and on the navigation bar when
            // it is not, and it is never lifted twice.
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .onSizeChanged { composerHeightPx = it.height }
                    .padding(horizontal = 4.dp, vertical = 10.dp)
            ) {
            // The reply strip and the composer are one column: the strip can never float
            // in the middle of the thread, it sits on the composer's own edge (Ahmed).
            Column {
            ChatThreadNotices(s)
            ChatVoiceNotices(s)
            ChatPinnedAndBanner(s)
            ChatJumpToNew(s)
            ChatComposerStack(s)
            }
            }
}
