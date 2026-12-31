package com.manzouma.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.manzouma.app.ui.components.iosTopFadeReversed
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clipToBounds
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.ChatAttachment
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.data.ChatReactionStore
import com.manzouma.app.ui.ChatSlice

/**
 * One message in the thread: the lines above it, the row that dissolves as it leaves, and
 * the bubble itself. The page builds one [ThreadRowScope] and hands it to every row, so a
 * row never has to know about the page (أحمد، ١٧ ديسمبر: الوضوح قبل عدد السطور).
 */
internal class ThreadRowHooks(
    val onOpenMenu: (ChatMessage, () -> androidx.compose.ui.geometry.Rect) -> Unit,
    val onOpenQuoted: (ChatMessage) -> Unit,
    val onCopy: (String) -> Unit,
    val onEdit: (ChatMessage) -> Unit,
    val onDeleteForMe: (ChatMessage) -> Unit,
    val onDismissMenu: () -> Unit,
    val onForward: (ChatMessage) -> Unit,
    val onDetails: (ChatMessage) -> Unit,
    val onStar: (ChatMessage) -> Unit,
    val onRetryCloud: (ChatMessage) -> Unit
)

internal class ThreadRowScope(
    val uiState: ChatSlice,
    val reactions: ChatReactionStore,
    val lang: AppLanguage,
    val now: Long,
    // The clock as a reader, for the one place that draws it (١٧ ديسمبر).
    val nowProvider: () -> Long,
    // The width the thread gives a row, measured once at the list (١٧ ديسمبر).
    val rowWidth: Dp,
    val fullHeightPx: Int,
    val visibleForThread: List<ChatMessage>,
    val listState: androidx.compose.foundation.lazy.LazyListState,
    val redLineTopDp: Dp,
    val interactions: ChatInteractions,
    val overlays: ChatOverlayFlags,
    val hooks: ThreadRowHooks
)

@Composable
internal fun ThreadMessage(
    msg: ChatMessage,
    index: Int,
    older: ChatMessage?,
    firstNewId: String?,
    newCount: Int,
    scope: ThreadRowScope
) {
    // In the reversed list the bubble below this one is the previous
    // index, so a run's bottom bubble is where the sender changes.
    val showTail = older == null || older.isFromNora != msg.isFromNora
    // A new day starts here: the line goes above the first message of it.
    val dayLabel = if (msg.sentAt > 0L &&
        (older == null || !com.manzouma.app.data.sameChatDay(older.sentAt, msg.sentAt))
    ) {
        com.manzouma.app.data.chatDayLabel(msg.sentAt, scope.lang, scope.now)
    } else {
        ""
    }
    // The tasks list's own row slot, and the same top dissolve mirrored for
    // a list laid out from its end: a message dims and shrinks towards its
    // own bottom edge as it leaves the top, instead of being cut at the
    // header. Nothing is removed here, so the slot is the row's own height.
    CollapsingRowSlot(
        removalProgress = { 1f },
        // The other pages' own per-row dissolve, in its reversed form
        // (Ahmed, ١٣ ديسمبر: «البلور مع التقلص»): a message shrinks and
        // dims as it goes under the header, the same values the tasks and
        // dev-file rows use, measured from the list's own end.
        modifier = Modifier
            // أول رسالة في رون جديد بتاخد فراغ أكبر (تليجرام).
            .padding(top = if (showTail && older != null) 8.dp else 0.dp)
            // An open menu draws over the messages below it, not under
            // them (found in a still: the next bubble sat on the panel).
            .zIndex(if (HarnessHooks.renderBubbleMenuFor == msg.id) 1f else 0f)
            // A row never paints over its neighbours while scrolling (Ahmed's video:
            // messages overlapped at the bottom of the thread).
            .clipToBounds()
            .then(
            if (com.manzouma.app.perf.PerfFlags.scrollFade) {
                Modifier.iosTopFadeReversed(
                    scope.listState,
                    msg.id,
                    // The dissolve starts above the header's bottom edge
                    // (Ahmed, ١١:٠٤ م), so a lighter scrim is enough to
                    // keep what is behind the header unreadable.
                    (if (scope.redLineTopDp > 0.dp) scope.redLineTopDp else 108.dp) + 40.dp
                )
            } else {
                Modifier
            }
        )
    ) {
        // No stagger rise in the thread: rows entering at the bottom while scrolling
        // translated over each other. The bubble's own enter is enough.
        androidx.compose.foundation.layout.Box {
            Column {
            ThreadMarks(
                dayLabel = dayLabel,
                isFirstNew = msg.id == firstNewId,
                newCount = newCount,
                isJumpTarget = msg.id == scope.overlays.highlightId.value,
                lang = scope.lang
            )
            ChatBubble(
                rowWidth = scope.rowWidth,
                state = BubbleState(
                    message = msg,
                    lang = scope.lang,
                    showTail = showTail,
                    reactions = scope.reactions,
                    now = scope.nowProvider,
                    pageHeightPx = scope.fullHeightPx,
                    dismissPickers = scope.interactions.dismissPickers.value,
                    quoted = msg.replyToId?.let { rid ->
                        scope.uiState.chatMessages.firstOrNull { it.id == rid }
                    },
                    // The message the search landed on, marked for a moment.
                    highlighted = msg.id == scope.overlays.highlightId.value,
                    searchWord = if (msg.id == scope.overlays.highlightId.value) scope.overlays.searchQuery.value else "",
                    topicReplies = scope.visibleForThread.count {
                        it.topic == msg.id && it.id != msg.id
                    },
                    historyFor = scope.interactions.historyFor.value,
                    selecting = scope.interactions.selectedIds.value.isNotEmpty(),
                    selectingText = msg.id == scope.interactions.selectTextId.value,
                    starred = msg.id in scope.interactions.starred.value,
                    failedCloud = msg.id in scope.uiState.failedCloudIds,
                    failedReason = scope.uiState.failedReasons[msg.id],
                    sendingLabel = scope.uiState.sendingStage[msg.id],
                    sending = msg.id in scope.uiState.sendingIds,
                    selected = msg.id in scope.interactions.selectedIds.value
                ),
                callbacks = BubbleCallbacks(
                    onReply = { scope.interactions.replyTo.value = it },
                    onOpenQuoted = scope.hooks.onOpenQuoted,
                    onOpenMedia = { att ->
                        // ملف كبير بيسأل الأول، والصغير بيفتح على طول.
                        if (com.manzouma.app.data.MediaOpenPolicy.needsConfirmation(att)) {
                            scope.interactions.pendingOpen.value = att
                        } else {
                            scope.interactions.viewerAlbum.value = listOf(att) to 0
                        }
                    },
                    onOpenAlbum = { list, index -> scope.interactions.viewerAlbum.value = list to index },
                    onOpenMenu = { m, where -> scope.hooks.onOpenMenu(m, where) },
                    onDismissMenu = scope.hooks.onDismissMenu,
                    onToggleHistory = { id ->
                        scope.interactions.historyFor.value = if (scope.interactions.historyFor.value == id) null else id
                    },
                    onCopy = { scope.hooks.onCopy(msg.text.get(scope.lang)) },
                    onEdit = { scope.hooks.onEdit(msg) },
                    onDeleteForMe = { scope.hooks.onDeleteForMe(msg) },
                    onSelect = { scope.interactions.selectedIds.value = setOf(msg.id) },
                    onSelectText = { scope.interactions.selectTextId.value = msg.id },
                    onForward = { scope.hooks.onForward(msg) },
                    onDetails = { scope.hooks.onDetails(msg) },
                    onStar = { scope.hooks.onStar(msg) },
                    onRetryCloud = { scope.hooks.onRetryCloud(msg) },
                    onOpenTopic = if (scope.interactions.openTopicId.value == null && msg.topic == msg.id) {
                        { scope.interactions.openTopicId.value = msg.topic }
                    } else {
                        null
                    },
                    onToggleSelected = {
                        scope.interactions.selectedIds.value = if (msg.id in scope.interactions.selectedIds.value) {
                            scope.interactions.selectedIds.value - msg.id
                        } else {
                            scope.interactions.selectedIds.value + msg.id
                        }
                    }
                ),
                modifier = Modifier.testTag("chat_bubble_${msg.id}")
            )
            }
        }
    }
}
