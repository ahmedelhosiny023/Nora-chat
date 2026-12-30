package com.manzouma.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ConnectorCatalog
import com.manzouma.app.data.ChatAttachment
import com.manzouma.app.data.ChatAttachmentKind
import com.manzouma.app.data.ChatMediaStore
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.data.ChatReactionStore
import com.manzouma.app.data.allAttachments
import com.manzouma.app.ui.ChatSlice
import com.manzouma.app.ui.components.ConfirmDialog
import com.manzouma.app.ui.theme.StatusNeedsYou

/** The three real pickers behind the attach circle and the header's dots. */
internal class ModalPicks(
    // خلفية الشات: صورتها هي، مش صورة البرنامج.
    val onPickBackground: () -> Unit,
    val onPickPhoto: () -> Unit,
    val onPickVideo: () -> Unit,
    val onPickFile: () -> Unit
)

/** The page's own measurements, so a layer knows where the header and the composer are. */
internal class ModalPage(
    val fullHeightPx: Int,
    val headerTopDp: Dp,
    val composerBottomDp: Dp
)

/** Everything the layers over the thread read and ask for. */
/** The two writes the bubble menu makes back into the page: the clipboard and the field. */
internal class ModalEdits(
    val onCopy: (String) -> Unit,
    val onEditText: (String) -> Unit,
    // النجمة: علامة على الرسالة في المفضلة.
    val onStar: (ChatMessage) -> Unit,
    // قرارات الجهاز (اللغة والقفل والكتم واللقط والخلفية) بقت في إعدادات الرئيسية.
)

internal class ModalsWiring(
    val lang: AppLanguage,
    val uiState: ChatSlice,
    val overlays: ChatOverlayFlags,
    val interactions: ChatInteractions,
    val actions: ChatActions,
    val reactions: ChatReactionStore,
    val mediaStore: ChatMediaStore,
    val picks: ModalPicks,
    val page: ModalPage,
    val menu: MutableState<Pair<ChatMessage, () -> Rect>?>,
    val viewer: ChatAttachment?,
    val edits: ModalEdits,
    val onJumpTo: (ChatMessage) -> Unit
)

/**
 * Everything that opens over the thread: the search, the topics, the two menus, the media
 * library, the photo viewer, the bubble menu and the one confirmation window. Each is drawn
 * only while its own flag says so, and each closes itself through the same flag.
 */
@Composable
internal fun ChatModals(w: ModalsWiring) {
    ChatPageRequest(w)
    ChatSearchOverlay(w)
    ChatVoiceHandover(w)
    ChatJumpMark(w)
    ChatTopicsOverlay(w)
    ChatHeaderMenuOverlay(w)
    ChatPagesMenuOverlay(w)
    ChatMemoryOverlay(w)
    ChatRemindersOverlay(w)
    ChatConnectionsOverlay(w)
    ChatSecurityOverlay(w)
    ChatSettingsOverlay(w)
    ChatAttachOverlay(w)
    ChatVaultOverlay(w)
    ChatMediaOverlay(w)
    ChatViewerOverlay(w)
    ChatBubbleMenuOverlay(w)
    ChatClearDialog(w)
    ChatDetailsOverlay(w)
    ChatRepliesOverlay(w)
    ChatLargeFileDialog(w)
}

/**
 * A page she asked for. It opens once, and the request is spent in the same breath — the
 * page is a place he can close, not a state that keeps pulling him back into it.
 */
@Composable
private fun ChatPageRequest(w: ModalsWiring) {
    val page = w.uiState.openPage
    LaunchedEffect(page) {
        if (page == null) return@LaunchedEffect
        when (page) {
            "memory" -> w.overlays.memoryOpen.value = true
            "reminders" -> w.overlays.remindersOpen.value = true
            "media" -> w.overlays.mediaOpen.value = true
            "topics" -> w.overlays.topicsOpen.value = true
            "settings" -> w.overlays.settingsOpen.value = true
            "security" -> w.overlays.securityOpen.value = true
            "close" -> {
                w.overlays.memoryOpen.value = false
                w.overlays.remindersOpen.value = false
                w.overlays.mediaOpen.value = false
                w.overlays.topicsOpen.value = false
                w.overlays.settingsOpen.value = false
                w.overlays.securityOpen.value = false
            }
        }
        w.actions.onPageOpened()
    }
}

@Composable
private fun ChatSearchOverlay(w: ModalsWiring) {
    if (w.overlays.searchOpen.value) {
        ChatSearchLayer(
            uiState = w.uiState,
            lang = w.lang,
            query = w.overlays.searchQuery.value,
            topicId = w.interactions.openTopicId.value,
            onQueryChange = { w.overlays.searchQuery.value = it },
            onSearchChat = w.actions.onSearchChat,
            onLoadMore = w.actions.onLoadMoreSearch,
            onClose = { w.overlays.searchOpen.value = false },
            onPick = { picked ->
                w.overlays.searchOpen.value = false
                w.onJumpTo(picked)
            }
        )
    }
    // What he sends is never out of sight: the thread is a list of topics, so a new
    // message that joined one of them opens that topic. Without this the answer he
    // just wrote lands inside a topic the page is not showing, and it reads as a
    // message that was never sent (Ahmed, ١٤ ديسمبر: «الرد مش بيتبعت»).
    // The page opens on the thread as it is. After that, only a message HE sends opens
    // its topic: hers must never move the thread, and his answer is followed by hers in
    // the same update, so the two are told apart by what is new, not by the last row.
    // A sent message stays on the page it was sent on: the thread draws every message
    // as it is, so nothing he sends can land in a place he is not looking at. The page
    // used to jump into the message's topic to keep it in sight, which hid the answer
    // that came with it (found by a red test, ١٤ ديسمبر).

    // بند ٧٦: a voice note that ends hands over to the next one in the thread.
}

@Composable
private fun ChatVoiceHandover(w: ModalsWiring) {
    LaunchedEffect(VoicePlayback.finished.value) {
        val ended = VoicePlayback.finished.value ?: return@LaunchedEffect
        VoicePlayback.finished.value = null
        val voices = w.uiState.chatMessages.filter { !it.deletedForMe }
            .flatMap { m -> m.allAttachments().map { m to it } }
            .filter { (_, a) -> a.kind == ChatAttachmentKind.VOICE }
        val at = voices.indexOfFirst { (_, a) -> a.path == ended }
        val next = voices.getOrNull(at + 1)?.second
        if (at >= 0 && next != null) VoicePlayback.play.value = next.path
    }

    // The mark on the message he jumped to: it holds for a moment, then goes.
}

@Composable
private fun ChatJumpMark(w: ModalsWiring) {
    LaunchedEffect(w.overlays.highlightId.value) {
        if (w.overlays.highlightId.value != null) {
            kotlinx.coroutines.delay(1800)
            w.overlays.highlightId.value = null
        }
    }

    // «المواضيع»: the chat as subjects, opened from the header's menu.
}

@Composable
private fun ChatTopicsOverlay(w: ModalsWiring) {
    if (w.overlays.topicsOpen.value) {
        TopicsScreen(
            uiState = w.uiState,
            onClose = { w.overlays.topicsOpen.value = false },
            onOpenMessage = { picked ->
                w.overlays.topicsOpen.value = false
                w.onJumpTo(picked)
            }
        )
    }

    // The chat's two menus, in the app's own material: a glass panel under the button
    // that opened it, on that button's own side, and a tap anywhere else to close.
}

@Composable
private fun ChatHeaderMenuOverlay(w: ModalsWiring) {
    if (w.overlays.headerMenuOpen.value) {
        ChatHeaderMenu(
            lang = w.lang,
            topPadding = if (w.page.headerTopDp > 0.dp) w.page.headerTopDp else 138.dp,
            onPickBackground = {
                w.overlays.headerMenuOpen.value = false
                w.picks.onPickBackground()
            },
            onSearch = {
                w.overlays.headerMenuOpen.value = false
                w.overlays.searchQuery.value = ""
                w.overlays.searchOpen.value = true
            },
            onClearChat = {
                w.overlays.headerMenuOpen.value = false
                w.overlays.confirmClearChat.value = true
            },
            onTopics = {
                w.overlays.headerMenuOpen.value = false
                w.overlays.topicsOpen.value = true
            },
            onToggleDeep = {
                w.overlays.headerMenuOpen.value = false
                w.actions.onToggleDeep()
            },
            onSettings = {
                w.overlays.headerMenuOpen.value = false
                w.overlays.settingsOpen.value = true
            },
            deepOn = w.uiState.deepOn,
            deepRemaining = w.uiState.deepRemaining,
            onDismiss = { w.overlays.headerMenuOpen.value = false }
        )
    }
}

@Composable
private fun ChatPagesMenuOverlay(w: ModalsWiring) {
    if (w.overlays.pagesMenuOpen.value) {
        ChatPagesMenu(
            lang = w.lang,
            topPadding = if (w.page.headerTopDp > 0.dp) w.page.headerTopDp else 138.dp,
            onConnections = {
                w.overlays.pagesMenuOpen.value = false
                w.overlays.connectionsOpen.value = true
            },
            onReminders = {
                w.overlays.pagesMenuOpen.value = false
                w.overlays.remindersOpen.value = true
            },
            onMemory = {
                w.overlays.pagesMenuOpen.value = false
                w.overlays.memoryOpen.value = true
            },
            onDismiss = { w.overlays.pagesMenuOpen.value = false }
        )
    }
}

/** «الذاكرة»: the rows she keeps, each with where it came from. */
@Composable
private fun ChatMemoryOverlay(w: ModalsWiring) {
    if (w.overlays.memoryOpen.value) {
        // The folder picker: his own Drive, chosen once. The phone's Drive app does the rest.
        val picker = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
        ) { uri -> if (uri != null) w.actions.onDriveFolderPicked(uri) }
        MemoryScreen(
            rows = memoryRows(w.uiState, w.lang),
            language = w.lang,
            background = w.uiState.chatBackground ?: w.uiState.customBackground,
            onClose = { w.overlays.memoryOpen.value = false },
            onDelete = { row -> w.actions.onDeleteMemory(row.id) },
            driveFolder = w.uiState.driveFolder,
            driveSyncedAt = w.uiState.driveSyncedAt,
            cloudSavedAt = w.uiState.cloudSavedAt,
            cloudSynced = w.uiState.cloudSynced,
            onPickDriveFolder = { picker.launch(null) },
            onOpenDriveCopy = { w.actions.onOpenDriveCopy() }
        )
    }
}

/** «التذكيرات»: what the phone will bring back, soonest at the top. */
@Composable
private fun ChatRemindersOverlay(w: ModalsWiring) {
    if (w.overlays.remindersOpen.value) {
        RemindersScreen(
            rows = reminderRows(w.uiState, w.lang),
            language = w.lang,
            background = w.uiState.chatBackground ?: w.uiState.customBackground,
            onClose = { w.overlays.remindersOpen.value = false },
            onDelete = { row -> w.actions.onDeleteReminder(row.id) }
        )
    }
}

/** «الاتصالات»: the four states, one row each. */
@Composable
private fun ChatConnectionsOverlay(w: ModalsWiring) {
    if (w.overlays.connectionsOpen.value) {
        ConnectionsScreen(
            rows = connectionRows(w.uiState, w.lang),
            language = w.lang,
            background = w.uiState.chatBackground ?: w.uiState.customBackground,
            onClose = { w.overlays.connectionsOpen.value = false },
            onConnect = { row -> w.actions.onConnectAccount(row.id) },
            onOpenLink = { row -> w.actions.onConnectAccount(row.id) }
        )
    }
}

/**
 * «الأمان والأذونات»: the three permissions, the vault, and the link to his own machine.
 * Nothing on it is drawn as working: each row reads the phone's own answer.
 */
@Composable
private fun ChatSecurityOverlay(w: ModalsWiring) {
    if (w.overlays.securityOpen.value) {
        SecurityScreen(
            language = w.lang,
            background = w.uiState.chatBackground ?: w.uiState.customBackground,
            permissions = w.uiState.permissions,
            vaultHasMaster = w.uiState.vaultHasMaster,
            vaultOpen = w.uiState.vaultOpen,
            nodeAddress = w.uiState.nodeAddress,
            nodeHasKey = w.uiState.nodeHasKey,
            nodeSaid = w.uiState.nodeSaid,
            onClose = { w.overlays.securityOpen.value = false },
            onAllow = { id -> w.actions.onAllowPermission(id) },
            onPattern = { pattern -> w.actions.onVaultPattern(pattern) },
            onNodeAddress = { value -> w.actions.onNodeAddress(value) },
            onNodeKey = { value -> w.actions.onNodeKey(value) },
            onNodeTest = { w.actions.onNodeTest() }
        )
    }
}

/** «الإعدادات»: the persona sheet over the chat. */
@Composable
private fun ChatSettingsOverlay(w: ModalsWiring) {
    if (w.overlays.settingsOpen.value) {
        SettingsSheet(
            persona = w.uiState.persona,
            language = w.lang,
            onClose = { w.overlays.settingsOpen.value = false },
            onSecurity = {
                w.overlays.settingsOpen.value = false
                w.overlays.securityOpen.value = true
            }
        )
    }
}

/** The reminders as the page draws them: her words, and the day and time they come back. */
private fun reminderRows(state: com.manzouma.app.ui.ChatSlice, lang: AppLanguage): List<ReminderRow> =
    state.reminders.map { reminder ->
        ReminderRow(
            id = reminder.id,
            text = reminder.text,
            whenText = formatMoment(reminder.at, lang),
            done = reminder.done
        )
    }

/** What she keeps, as the page draws it: the words, where they came from, and the day. */
private fun memoryRows(state: com.manzouma.app.ui.ChatSlice, lang: AppLanguage): List<MemoryRow> =
    state.memoryFacts.map { fact ->
        MemoryRow(
            id = fact.id,
            text = fact.text,
            source = if (fact.source.isBlank()) BiText("من كلامك", "From you").get(lang) else fact.source,
            whenText = formatMoment(fact.at, lang)
        )
    }

/**
 * The connections page: the catalog's six, in its order, each with where it stands. The list
 * comes from one place, so a connector cannot appear on the page and be unknown to the app.
 */
private fun connectionRows(
    state: com.manzouma.app.ui.ChatSlice,
    lang: AppLanguage
): List<ConnectionRow> = ConnectorCatalog.ALL.map { connector ->
    val short = connector.title.substringBefore(" — ")
    ConnectionRow(
        id = connector.id,
        name = short,
        initial = short.take(1).uppercase(),
        // How it connects, said plainly, then what it does: the provider's own sign-in for the
        // ones that have a real OAuth flow, or "not available yet" and what is missing for the
        // rest. A blocked row says why, in the worker's own few words.
        line = state.blockedAccounts[connector.id]
            ?: listOf(connector.how.get(lang), connector.note.get(lang))
                .filter { it.isNotBlank() }
                .joinToString(" — "),
        state = when {
            // No open API worth using: it connects in the app's own browser.
            connector.via == "browser" -> ConnectState.BROWSER
            ConnectorCatalog.signInOf(connector.id) !in state.connectedAccounts ->
                if (state.blockedAccounts.containsKey(connector.id)) {
                    ConnectState.BLOCKED
                } else {
                    ConnectState.NOT_CONNECTED
                }
            state.blockedAccounts.containsKey(connector.id) -> ConnectState.BLOCKED
            // The worker has not reported per-service grants: the account being linked is
            // all the phone knows, so every row on that sign-in reads connected.
            state.grantedServices.isEmpty() -> ConnectState.CONNECTED
            connector.id in state.grantedServices -> ConnectState.CONNECTED
            else -> ConnectState.NEEDS_SCOPE
        }
    )
}

@Composable
private fun ChatAttachOverlay(w: ModalsWiring) {
    if (w.overlays.attachMenuOpen.value) {
        ChatAttachMenu(
            lang = w.lang,
            bottomPadding = w.page.composerBottomDp,
            onPickPhoto = {
                w.overlays.attachMenuOpen.value = false
                w.picks.onPickPhoto()
            },
            onPickVideo = {
                w.overlays.attachMenuOpen.value = false
                w.picks.onPickVideo()
            },
            onPickFile = {
                w.overlays.attachMenuOpen.value = false
                w.picks.onPickFile()
            },
            onOpenVault = {
                w.overlays.attachMenuOpen.value = false
                w.overlays.vaultOpen.value = true
            },
            onDismiss = { w.overlays.attachMenuOpen.value = false }
        )
    }

    // The library, over the chat, from her photo. It is the chat's own media and
    // nothing else: the pictures, videos, voice notes, files and links he sent here.
}

@Composable
private fun ChatVaultOverlay(w: ModalsWiring) {
    if (w.overlays.vaultOpen.value) {
        ChatVaultSheet(
            lang = w.lang,
            bottomPadding = w.page.composerBottomDp,
            onClose = { w.overlays.vaultOpen.value = false }
        )
    }
}

@Composable
private fun ChatMediaOverlay(w: ModalsWiring) {
    if (w.overlays.mediaOpen.value) {
        ChatMediaLayer(
            uiState = w.uiState,
            store = w.mediaStore,
            onDelete = w.actions.onDeleteMedia,
            onSend = { item ->
                w.overlays.mediaOpen.value = false
                val source = w.uiState.chatMessages.firstOrNull { it.id == item.messageId }
                val att = item.toChatAttachment()
                when {
                    // «إرسال» stages the ITEM itself as a reply on the message it came
                    // from: it sits in the bar above the composer with its thumbnail, he
                    // writes his own words on it, and the send takes both. It used to stage
                    // a quote of the original message and drop the file, so nothing went out
                    // (أحمد، ١٨ ديسمبر: «بيحط العنصر نفسه في شريط فوق الكومبوزر واكتب عليه»).
                    source != null && att != null -> {
                        w.interactions.replyTo.value = source
                        w.interactions.stagedAttachment.value = att
                    }
                    else -> w.edits.onEditText(item.link.orEmpty())
                }
            },
            onOpenMessage = { item ->
                w.overlays.mediaOpen.value = false
                w.uiState.chatMessages.firstOrNull { it.id == item.messageId }
                    ?.let { w.onJumpTo(it) }
            },
            onClose = { w.overlays.mediaOpen.value = false }
        )
    }

    // A photo opened from the thread: full screen over the chat, closed by a tap
    // anywhere or by the button on its corner (Ahmed, ١٤ ديسمبر).
}

@Composable
private fun ChatViewerOverlay(w: ModalsWiring) {
    // الصورة بتتقرا من الحالة هنا، مش من قيمة بايتة: `viewer` حقل عادي على حالة الصفحة،
    // وتغييره ما بيعملش recompose للطبقة دي، فالضغط على الصورة كان بيسيب الشاشة زي ما هي.
    val album = w.interactions.viewerAlbum.value
    val open = album?.let { (list, index) -> list.getOrNull(index) ?: list.firstOrNull() } ?: w.viewer
    open?.let { att ->
        ChatPhotoViewer(
            att = att,
            album = w.interactions.viewerAlbum.value,
            lang = w.lang,
            onShowIndex = { at -> w.interactions.viewerAlbum.value = w.interactions.viewerAlbum.value?.first?.let { it to at } },
            onClose = { w.interactions.viewerAlbum.value = null }
        )
    }

    // القايمة بتترسم على جذر الصفحة، مش جوه الشات: البالونة بتبلّغ مكانها بإحداثيات
    // الشاشة، فالقايمة بتستخدمها زي ما هي، من غير طرح ولا تقدير (أحمد، ١٥ ديسمبر).
}

@Composable
private fun ChatBubbleMenuOverlay(w: ModalsWiring) {
    w.menu.value?.let { open ->
        val m = open.first
        MenuInThread(
            message = m,
            rect = open.second,
            pageHeightPx = w.page.fullHeightPx,
            lang = w.lang,
            onReact = { emoji ->
                w.reactions.toggle(m.id, emoji)
                w.menu.value = null
            },
            entries = menuEntries(
                message = m,
                onCopy = {
                    w.edits.onCopy(m.text.get(w.lang))
                    w.menu.value = null
                },
                onEdit = {
                    w.edits.onEditText(m.text.get(w.lang))
                    w.interactions.editingId.value = m.id
                    w.menu.value = null
                },
                onDeleteAttachment = {
                    w.menu.value = null
                    w.actions.onDeleteAttachment(m.id)
                },
                onDeleteForMe = {
                    w.menu.value = null
                    w.interactions.undoMessage.value = m
                    w.actions.onDeleteForMe(m.id)
                },
                onSelect = {
                    w.menu.value = null
                    w.interactions.selectedIds.value = setOf(m.id)
                },
                onSelectText = {
                    w.interactions.selectTextId.value = m.id
                    w.menu.value = null
                },
                onForward = {
                    w.menu.value = null
                    w.actions.onForwardMessage(m)
                },
                onDetails = {
                    w.menu.value = null
                    w.interactions.detailsFor.value = m
                },
                onStar = {
                    w.menu.value = null
                    w.edits.onStar(m)
                },
                onReplies = {
                    w.menu.value = null
                    w.interactions.repliesFor.value = m
                },
                starred = m.id in w.interactions.starred.value
            )
        )
    }

    // «كلير شات» asks first: it is the one thing on this page that cannot be undone,
    // in the app's one confirmation window.
}

@Composable
private fun ChatClearDialog(w: ModalsWiring) {
    if (w.overlays.confirmClearChat.value) {
        ConfirmDialog(
            // One delete window for the whole app: a title and two buttons (Ahmed).
            title = BiText("تأكيد الحذف", "Confirm delete").get(w.lang),
            confirmLabel = BiText("امسح", "Clear").get(w.lang),
            cancelLabel = BiText("تراجع", "Back").get(w.lang),
            confirmColor = StatusNeedsYou,
            onConfirm = {
                w.mediaStore.clear()
                w.actions.onClearChat()
                w.overlays.confirmClearChat.value = false
            },
            onDismiss = { w.overlays.confirmClearChat.value = false },
            confirmTag = "chat_clear_confirm",
            cancelTag = "chat_clear_cancel"
        )
    }
}

/** The message's own details, over the thread, closed by a tap anywhere. */
@Composable
private fun ChatDetailsOverlay(w: ModalsWiring) {
    w.interactions.detailsFor.value?.let { message ->
        MessageDetailsSheet(
            message = message,
            lang = w.lang,
            onClose = { w.interactions.detailsFor.value = null }
        )
    }
}

/** كل الردود على رسالة، فوق الشات: قايمة واحدة، والدوسة على رد بتقفز عليه. */
@Composable
private fun ChatRepliesOverlay(w: ModalsWiring) {
    w.interactions.repliesFor.value?.let { message ->
        val replies = w.uiState.chatMessages.filter {
            it.topic == message.id && it.id != message.id && !it.deletedForMe
        }
        MessageRepliesSheet(
            message = message,
            replies = replies,
            lang = w.lang,
            now = System.currentTimeMillis(),
            onOpen = { reply ->
                w.interactions.repliesFor.value = null
                w.onJumpTo(reply)
            },
            onClose = { w.interactions.repliesFor.value = null }
        )
    }
}

/** ملف كبير: سؤال واحد بالحجم، وبعدها يتفتح أو ما يتفتحش. */
@Composable
private fun ChatLargeFileDialog(w: ModalsWiring) {
    w.interactions.pendingOpen.value?.let { att ->
        val size = com.manzouma.app.data.MediaOpenPolicy.sizeLabel(
            com.manzouma.app.data.MediaOpenPolicy.sizeOf(att),
            w.lang
        )
        ConfirmDialog(
            title = BiText("فتح الملف؟", "Open the file?").get(w.lang),
            body = BiText("حجمه $size", "It is $size").get(w.lang),
            confirmLabel = BiText("افتح", "Open").get(w.lang),
            cancelLabel = BiText("إلغاء", "Cancel").get(w.lang),
            confirmColor = androidx.compose.ui.graphics.Color(0xFF35D6F2),
            onConfirm = {
                w.interactions.viewerAlbum.value = listOf(att) to 0
                w.interactions.pendingOpen.value = null
            },
            onDismiss = { w.interactions.pendingOpen.value = null },
            confirmTag = "chat_large_open_confirm",
            cancelTag = "chat_large_open_cancel"
        )
    }
}
