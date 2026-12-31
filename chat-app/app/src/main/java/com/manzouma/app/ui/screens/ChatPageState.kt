package com.manzouma.app.ui.screens

import android.content.Context
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.manzouma.app.chat.VoiceRecorder
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.ChatAttachment
import com.manzouma.app.data.ChatMediaStore
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.data.ChatReactionStore
import com.manzouma.app.ui.ChatSlice
import com.manzouma.app.ui.components.ScrollMemory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The thread is on its end when its first row is the one at the bottom of the list. */
private fun atEnd(listState: LazyListState): Boolean = listState.firstVisibleItemIndex <= 1

/**
 * Everything the chat page keeps between recompositions: the state, the effects that move
 * the thread, the two menus, and the pickers. The page itself only draws.
 */
internal class ChatPageState(val uiState: ChatSlice, val actions: ChatActions) {
    lateinit var mediaStore: ChatMediaStore
    lateinit var overlays: ChatOverlayFlags
    lateinit var interactions: ChatInteractions
    lateinit var voice: ChatVoiceState
    lateinit var pageScope: CoroutineScope
    lateinit var lang: AppLanguage
    lateinit var reactions: ChatReactionStore
    lateinit var context: Context
    lateinit var draft: ChatDraft
    lateinit var recorder: VoiceRecorder
    lateinit var voiceControls: ChatVoicePlayer
    var voiceProgress: Float = 0f
    lateinit var micPermission: ManagedActivityResultLauncher<String, Boolean>
    lateinit var micDenied: MutableState<Boolean>
    var now: Long = 0L
    /**
     * The clock, read where it is drawn. A bubble used to carry the number itself, so the
     * thirty-second tick recomposed every bubble on the page; the holder hands out one
     * stable reader instead, and only the time row reads it (١٧ ديسمبر).
     */
    val nowProvider: () -> Long = { now }
    lateinit var listState: LazyListState
    lateinit var visibleForThread: List<ChatMessage>
    lateinit var pickBackground: ManagedActivityResultLauncher<androidx.activity.result.PickVisualMediaRequest, android.net.Uri?>
    lateinit var pickImage: ManagedActivityResultLauncher<androidx.activity.result.PickVisualMediaRequest, android.net.Uri?>
    lateinit var pickFile: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>
    lateinit var composerHeight: MutableIntState
    lateinit var threadSettled: MutableState<Boolean>
    lateinit var density: Density
    lateinit var redLineHeight: MutableIntState
    var fadeBandDp: Dp = 24.dp
    lateinit var fullHeight: MutableIntState
    lateinit var menuFor: MutableState<Pair<ChatMessage, () -> androidx.compose.ui.geometry.Rect>?>
    var viewer: ChatAttachment? = null
    lateinit var shareContext: Context
    lateinit var jumpTo: (ChatMessage) -> Unit
    lateinit var copyText: (String) -> Unit
    lateinit var seenPrefs: android.content.SharedPreferences
    lateinit var latestMessages: State<List<ChatMessage>>
    var firstNewId: String? = null
    var newCount: Int = 0
    var lastSeenAt: Long = 0L

    /** The header's own height as it is drawn, so the band and the mask read one number. */
    val redLineTopDp: Dp get() = with(density) { redLineHeight.intValue.toDp() }
}

@Composable
internal fun rememberChatPageState(
    uiState: ChatSlice,
    actions: ChatActions,
    focusMessageId: String?,
    pageProgress: () -> Float
): ChatPageState {
    val s = ChatPageState(uiState, actions)
    ChatBasics(s)
    ChatVoiceParts(s)
    ChatThreadScroll(s, focusMessageId, pageProgress)
    ChatMenus(s)
    return s
}

/** The page's own objects: the two stores, the overlays, the draft, the pickers and the clock. */
@Composable
private fun ChatBasics(s: ChatPageState) {
    val uiState = s.uiState
    val actions = s.actions
    val mediaStore = remember { com.manzouma.app.data.ChatMediaStore() }
    val overlays = rememberChatOverlayFlags()
        val interactions = rememberChatInteractions()
    val voice = rememberChatVoice()
    // The library, opened from her photo, and the header's own menu.
    // The + on the composer: its own menu, drawn at page level so it can be our glass.
    // A menu opens with the keyboard out of the way: it used to land over a keyboard that
    // was still up, half off the composer (Ahmed).
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(overlays.attachMenuOpen.value, overlays.headerMenuOpen.value) {
        if (overlays.attachMenuOpen.value || overlays.headerMenuOpen.value) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }
    // «سيرش في الشات»: the box, what he typed, and the message he jumped to.
    // «المواضيع»: the chat read as subjects instead of one long thread.
    // شريط خفيف فوق الشات للحاجات اللي تحصل وهو مفتوح (بند ٨٥).
    // الرسايل المثبتة (المرحلة ٤ بند ٢). تتقرا بعد ما السياق يبقى في الإيد.
    // الرسالة اللي بنشوف كل ردودها (المرحلة ٤ بند ٣).
    // The page's own scope: the search jump scrolls the thread from here.
    val pageScope = rememberCoroutineScope()
    val lang = uiState.language
    // The reactions, local to this page for now. The model is its own class so a remote
    // store can replace it without touching the chat.
    val reactions = remember { com.manzouma.app.data.ChatReactionStore() }
    val context = androidx.compose.ui.platform.LocalContext.current
    // ١٧: where he left off. The newest message time he had on screen when the page last
    // closed; what Nora wrote after it is new, and the thread says so once, where it starts.
    val seenPrefs = remember {
        context.getSharedPreferences("manzouma_chat_seen", android.content.Context.MODE_PRIVATE)
    }
    val latestMessages = rememberUpdatedState(uiState.chatMessages)
    val lastSeenAt = remember { HarnessHooks.renderLastSeenAt ?: seenPrefs.getLong("seen", 0L) }
    val firstNewId = remember {
        if (lastSeenAt <= 0L) null
        else uiState.chatMessages
            .filter { it.isFromNora && !it.deletedForMe && it.sentAt > lastSeenAt }
            .minByOrNull { it.sentAt }?.id
    }
    val newCount = remember {
        if (lastSeenAt <= 0L) 0
        else uiState.chatMessages.count {
            it.isFromNora && !it.deletedForMe && it.sentAt > lastSeenAt
        }
    }
    // The draft: what he typed is kept in the app's own storage, so closing the chat or
    // the app and coming back does not lose it (Ahmed، ١٤ ديسمبر).
    val draftPrefs = remember {
        context.getSharedPreferences("manzouma_chat_draft", android.content.Context.MODE_PRIVATE)
    }
    val draft = rememberChatDraft(
        prefs = draftPrefs,
        initial = HarnessHooks.renderComposerDraft ?: draftPrefs.getString("draft", "").orEmpty()
    )
    // فشل التسجيل: بيتقال لأحمد في بار صغير، مش بيسكت.
    // The voice note: the recorder, whether it is running, and the seconds on screen.
    s.mediaStore = mediaStore
    s.overlays = overlays
    s.interactions = interactions
    s.voice = voice
    s.pageScope = pageScope
    s.lang = lang
    s.reactions = reactions
    s.context = context
    s.seenPrefs = seenPrefs
    s.latestMessages = latestMessages
    s.firstNewId = firstNewId
    s.newCount = newCount
    s.lastSeenAt = lastSeenAt
    s.draft = draft
}

/** The recorder, the level meter, the player and the mic's one permission. */
@Composable
private fun ChatVoiceParts(s: ChatPageState) {
    val voice = s.voice
    val uiState = s.uiState
    val context = s.context
    val actions = s.actions
    val seenPrefs = s.seenPrefs
    val latestMessages = s.latestMessages
    val recorder = remember { VoiceRecorder(context) }
    // A recording that stopped when he lifted his finger, waiting for send or cancel.
    LaunchedEffect(voice.recording.value) {
        if (voice.recording.value) {
            voice.recordSeconds.intValue = 0
            while (voice.recording.value) {
                delay(1000)
                voice.recordSeconds.intValue += 1
            }
        }
    }
    // الموجة الحيّة، وتشغيل النوتة قبل الإرسال (أحمد، ٨:٢٣ ص).
    val voiceProgress: Float = (voice.voicePosMs.intValue.toFloat() / voice.voiceDurationMs.intValue.toFloat())
        .coerceIn(0f, 1f)
    val voiceControls = remember { ChatVoicePlayer(voice) }
    // Leaving the page takes the player with it, and the note he never sent does not stay
    // behind in the cache (بند ١ و٢ من الجرد).
    DisposableEffect(Unit) {
        onDispose {
            voiceControls.stop()
            runCatching {
                val newest = latestMessages.value.maxOfOrNull { it.sentAt } ?: 0L
                if (newest > 0L) seenPrefs.edit {
                putLong("seen", newest)
            }
            }
            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:seekVoiceTo failed", it) }
            if (voice.recording.value) runCatching { recorder.cancel() }.onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt: a guarded call failed", it) }
            voice.pendingVoice.value?.let {
                runCatching { it.delete() }
                    .onFailure {
                        android.util.Log.w("Manzouma", "ChatPanel.kt: a guarded call failed", it)
                    }
            }
        }
    }
    // عدّاد التشغيل: بيتحرك كل ٥٠ مللي وهو شغّال.
    LaunchedEffect(voice.voicePlaying.value) {
        while (voice.voicePlaying.value) {
            voice.voicePosMs.intValue = runCatching { voice.voicePlayer.value?.currentPosition ?: 0 }.getOrDefault(0)
            delay(50)
        }
    }
    // مستوى الصوت أثناء التسجيل: بار كل ٧٠ مللي.
    LaunchedEffect(voice.recording.value) {
        if (voice.recording.value) {
            voice.voiceLevels.clear()
            while (voice.recording.value) {
                val amp = recorder.maxAmplitude().toFloat()
                val norm = (amp / 32767f).coerceIn(0f, 1f)
                // سكوت تام (أو رندر ثابت): بنحط تمويج بسيط عشان الموجة تبان موجة.
                val level = if (norm <= 0.001f) {
                    0.14f + ((voice.voiceLevels.size * 37) % 11) / 34f
                } else {
                    0.12f + norm * 0.88f
                }
                voice.voiceLevels.add(level)
                if (voice.voiceLevels.size > 60) voice.voiceLevels.removeAt(0)
                delay(70)
            }
        }
    }
    // «المايك مرفوض»: the page says it, and gives the one button that fixes it (بند ٥٤).
    val micDeniedState = remember { mutableStateOf(false) }
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micDeniedState.value = false
            voice.recording.value = recorder.start()
        } else {
            micDeniedState.value = true
        }
    }
    DisposableEffect(Unit) { onDispose { recorder.cancel() } }
    // The clock the thread reads: it ticks, so a label written today turns into «امبارح»
    // and then into a date without anyone touching the message (Ahmed, ١٤ ديسمبر).
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            kotlinx.coroutines.delay(30_000)
        }
    }
    // A message that carried its own end is taken away when the moment comes (بند ٦٥).
    LaunchedEffect(now, uiState.chatMessages.size) {
        uiState.chatMessages
            .filter { it.expiresAt in 1..now && !it.deletedForAll }
            .forEach { actions.onDeleteForMe(it.id) }
    }
    s.recorder = recorder
    s.voiceControls = voiceControls
    s.voiceProgress = voiceProgress
    s.micDenied = micDeniedState
    s.micPermission = micPermission
    s.now = now
}

/** Where the thread sits: its end, the keyboard, the older page and the jump it was opened on. */
@Composable
private fun ChatThreadScroll(s: ChatPageState, focusMessageId: String?, pageProgress: () -> Float) {
    val uiState = s.uiState
    val actions = s.actions
    val interactions = s.interactions
    val listState = ScrollMemory.chat
    // The topic he opened. The thread shows the topics themselves until one is opened.
    // The thread the page draws: what is his to see, and the open topic when one is open.
    // Every jump and the older page index this list, never the whole thread (review,
    // ١٥ ديسمبر).
    val visibleForThread = remember(uiState.chatMessages, interactions.openTopicId.value) {
        val seen = uiState.chatMessages.filter { !it.deletedForMe }
        if (interactions.openTopicId.value == null) seen else seen.filter { it.topic == interactions.openTopicId.value }
    }
    // The real pickers behind the attach circle: the system photo picker for photos and
    // video (no storage permission needed), and the document picker for any other file.
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) actions.onAttach(uri) }
    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) actions.onAttach(uri) }
    // The header's three dots: the gallery, for the chat's own background.
    val pickBackground = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) actions.onBackgroundPicked(uri) }
    // The composer's measured height: the thread's bottom padding and the re-scroll to
    // the end both read it.
    val composerHeight = remember { mutableIntStateOf(0) }

    // The thread only follows the end when it is already there: a message that arrives
    // while the history is being read must not pull the list out from under the finger.
    // The thread's dissolve is off until the thread has done its first snap to the end:
    // a snap that lands after the first frame must not show a row dissolving on a message
    // he is not looking at.
    val threadSettledState = remember { mutableStateOf(false) }
    LaunchedEffect(uiState.chatMessages.size) {
        if (focusMessageId == null || uiState.chatMessages.isNotEmpty()) {
            val last = uiState.chatMessages.lastOrNull()
            // His own message always brings the thread to its end (Ahmed, ١:١٦ ص): a
            // message he just sent is never left half under the composer, whatever the
            // scroll position was. A message from Nora follows only if he was already at
            // the end, so reading further up is never yanked away from him.
            if (last != null && (!last.isFromNora || atEnd(listState))) {
                // A message that arrives while the page is still growing out of its card
                // waits for it to rest: a scroll inside the scaling layer reads as a jump.
                while (pageProgress() < 1f) androidx.compose.runtime.withFrameNanos { }
                // One frame for the new row to be measured, so the jump lands on its real
                // height with the keyboard already counted.
                androidx.compose.runtime.withFrameNanos { }
                listState.animateScrollToItem(0)
                // The animation can stop while a tall new row is still being measured, and
                // the last bubble ends up half under the composer (Ahmed). One frame later
                // the row's real height is known, and the snap puts the thread exactly on
                // its end.
                androidx.compose.runtime.withFrameNanos { }
                listState.scrollToItem(0)
            }
        }
    }

    // The first jump runs before the thread has been measured, so it can land short and
    // leave the last message half under the composer. Once the rows exist and the
    // composer has its height, the thread is put back on the end.
    // The row count and the keyboard height are read through derived state: reading
    // layoutInfo straight in the composition recomposed the whole page on every layout
    // pass, and these two only matter when they actually change.
    val rowCount by remember { derivedStateOf { listState.layoutInfo.totalItemsCount } }
    LaunchedEffect(rowCount, composerHeight.intValue) {
        val nothingFocused = focusMessageId == null
        val hasMessages = uiState.chatMessages.isNotEmpty()
        val hasRows = rowCount > 0
        val canStickToEnd = nothingFocused && hasMessages && hasRows
        if (canStickToEnd && atEnd(listState)) {
            listState.scrollToItem(0)
        }
        // The thread is on its end once its rows exist: from here on the dissolve is live.
        threadSettledState.value = rowCount > 0
    }

    // The keyboard opening moves the composer up; the thread comes with it, so the last
    // message stays the one he is looking at.
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val imeBottomPx by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) }
    }
    LaunchedEffect(imeBottomPx) {
        // The keyboard opening moves the composer up and the thread with it. It used to be
        // an animated scroll followed by a snap, so the thread travelled twice on every
        // open and read as a shake (أحمد). One frame to let the new height settle, then
        // one snap: the thread lands on its end and stops there.
        if (imeBottomPx > 0 && uiState.chatMessages.isNotEmpty() && atEnd(listState)) {
            androidx.compose.runtime.withFrameNanos { }
            listState.scrollToItem(0)
        }
    }

    // Opened from a notification: land on the message it was about. A message the thread
    // does not hold (an older one, or one from another device) leaves the thread where it
    // is instead of jumping somewhere wrong.
    LaunchedEffect(focusMessageId, uiState.chatMessages.size) {
        val wanted = focusMessageId ?: return@LaunchedEffect
        val index = visibleForThread.indexOfFirst { it.id == wanted }
        if (index >= 0) {
            listState.scrollToItem(com.manzouma.app.data.reversedIndex(visibleForThread.size, index))
        }
    }

    s.listState = listState
    s.visibleForThread = visibleForThread
    s.pickBackground = pickBackground
    s.pickImage = pickImage
    s.pickFile = pickFile
    s.composerHeight = composerHeight
    s.threadSettled = threadSettledState
    s.density = density
}

/** The bubble's menu, the photo viewer, the way back, and the two writes into the page. */
@Composable
private fun ChatMenus(s: ChatPageState) {
    val interactions = s.interactions
    val overlays = s.overlays
    val listState = s.listState
    val uiState = s.uiState
    val actions = s.actions

        val fullHeight = remember { mutableIntStateOf(0) }
        // Any tap on the thread that is not on a bubble closes an open reaction picker.
        // The message whose menu is open, and where its bubble sits. The menu is drawn by
        // the page over the thread, not by the row: inside the row it was drawn under the
        // bubbles that follow it, and their text showed through the panel (still, ١٤ ديسمبر).
        // The message the last delete took, and the five seconds he has to bring it back.
        // The message whose words he is picking a part of (Ahmed, بند ٢٢).
        // البالونة بتبلّغ مكانها ليف، مش صورة وقت الفتح: القايمة بتقرأ الإحداثيات في
        // الـlayout فتفضل على الفقاعة لو الشات اتحرك تحتها (أحمد، ١٥ ديسمبر).
        val menuForState = remember {
            mutableStateOf<Pair<ChatMessage, () -> androidx.compose.ui.geometry.Rect>?>(null)
        }
            LaunchedEffect(interactions.dismissPickers.value) {
            if (interactions.dismissPickers.value > 0) menuForState.value = null
        }
        // الشريط بيتقفل بالسكرول بالصباع بس. isScrollInProgress بيبقى true كمان مع
        // السكرول التلقائي (رسالة جديدة بتوصل)، وكان بيقفل الشريط وهو بيختار.
        LaunchedEffect(Unit) {
            listState.interactionSource.interactions.collect { interaction ->
                if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start &&
                    menuForState.value != null
                ) {
                    menuForState.value = null
                }
            }
        }
        // زرار الرجوع في الموبايل يقفل الشريط الأول، مش الشات.
        androidx.activity.compose.BackHandler(enabled = menuForState.value != null) {
            menuForState.value = null
        }
        // The message he swiped to answer: shown over the composer until he sends or cancels.
        // The photo or video he opened from the thread: full screen over the chat, closed by
        // a tap or by the button on its corner (Ahmed).
        // The opened picture or video, and the album it came from: one item is an album of
        // one, so the same page serves both (Ahmed, بند ٣٣).
        val viewer: ChatAttachment? = interactions.viewerAlbum.value?.let { (list, index) ->
            list.getOrNull(index)
        }
        // An item sent from the library: it waits here until he writes on it and sends,
        // instead of going into the thread on its own (Ahmed, ١٤ ديسمبر).
        // The thread asks for the page before it as he reaches the top, the way a server-backed
    // thread pages (Ahmed, ١٤ ديسمبر).
    val nearTop by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            com.manzouma.app.data.shouldLoadOlder(
                info.visibleItemsInfo.lastOrNull()?.index ?: -1,
                info.totalItemsCount
            )
        }
    }
    LaunchedEffect(nearTop, uiState.hasOlderMessages) {
        if (nearTop && uiState.hasOlderMessages) actions.onLoadOlder()
    }
    // The message whose old versions are open under it.
        // The messages he has picked, and whether picking is on at all.
        val shareContext = androidx.compose.ui.platform.LocalContext.current
        // The topic he opened. The thread shows the topics themselves until one is opened,
        // then it shows that topic's messages (Ahmed, ١٤ ديسمبر).
        // Going to a message from anywhere — a search hit, a library item, a topic row,
        // or the quote inside a bubble: the topic it lives in opens first, then the
        // thread lands on it and lights it (Ahmed, ١٤ ديسمبر).
        val jumpTo: (ChatMessage) -> Unit = { target ->
            interactions.openTopicId.value = target.topic
            overlays.highlightId.value = target.id
            interactions.pendingJump.value = target.id
        }
        // The scroll happens after the list has been rebuilt for the topic that was just
        // opened: scrolling first landed on the index of the old list (review, ١٤ ديسمبر).
        LaunchedEffect(interactions.pendingJump.value, interactions.openTopicId.value) {
            val id = interactions.pendingJump.value ?: return@LaunchedEffect
            androidx.compose.runtime.withFrameNanos { }
            val thread = uiState.chatMessages
                .filter { !it.deletedForMe && it.topic == interactions.openTopicId.value }
            val index = thread.indexOfFirst { it.id == id }
            if (index >= 0) listState.animateScrollToItem(thread.size - 1 - index)
            interactions.pendingJump.value = null
        }
        // The message he is rewriting in the composer.
        // الـClipboardManager القديم بقى deprecated: الـClipboard الجديد بياخد ClipEntry
        // والكتابة بقت suspend، فبنكتب من scope الصفحة (ترحيل، ١٥ ديسمبر).
        val clipboard = androidx.compose.ui.platform.LocalClipboard.current
        val clipScope = androidx.compose.runtime.rememberCoroutineScope()
        val copyText: (String) -> Unit = { words ->
            clipScope.launch {
                clipboard.setClipEntry(
                    androidx.compose.ui.platform.ClipEntry(
                        android.content.ClipData.newPlainText("", words)
                    )
                )
            }
        }
        // The system back closes what is open on top of the chat, one layer at a time, and
        // only then leaves the chat. From the library it used to pop the whole page and
        // land him on the home screen (Ahmed, ١٤ ديسمبر).
        // Every page/menu over the chat: system back returns to the previous
        // layer, one at a time, and only leaves the app from the chat itself
        // (Ahmed: back was exiting the app from inner pages).
        val anyOverlayOpen = viewer != null ||
            overlays.mediaOpen.value || overlays.searchOpen.value || overlays.topicsOpen.value ||
            overlays.attachMenuOpen.value || overlays.headerMenuOpen.value ||
            overlays.pagesMenuOpen.value || overlays.vaultOpen.value ||
            overlays.confirmClearChat.value || overlays.memoryOpen.value ||
            overlays.remindersOpen.value || overlays.connectionsOpen.value ||
            overlays.securityOpen.value || overlays.settingsOpen.value ||
            interactions.openTopicId.value != null ||
            interactions.selectedIds.value.isNotEmpty() ||
            interactions.replyTo.value != null ||
            interactions.detailsFor.value != null ||
            interactions.repliesFor.value != null
        androidx.activity.compose.BackHandler(enabled = anyOverlayOpen) {
            when {
                interactions.viewerAlbum.value != null -> interactions.viewerAlbum.value = null
                overlays.confirmClearChat.value -> overlays.confirmClearChat.value = false
                overlays.attachMenuOpen.value -> overlays.attachMenuOpen.value = false
                overlays.headerMenuOpen.value -> overlays.headerMenuOpen.value = false
                overlays.pagesMenuOpen.value -> overlays.pagesMenuOpen.value = false
                overlays.vaultOpen.value -> overlays.vaultOpen.value = false
                overlays.connectionsOpen.value -> overlays.connectionsOpen.value = false
                overlays.securityOpen.value -> overlays.securityOpen.value = false
                overlays.settingsOpen.value -> overlays.settingsOpen.value = false
                overlays.memoryOpen.value -> overlays.memoryOpen.value = false
                overlays.remindersOpen.value -> overlays.remindersOpen.value = false
                overlays.mediaOpen.value -> overlays.mediaOpen.value = false
                overlays.searchOpen.value -> overlays.searchOpen.value = false
                overlays.topicsOpen.value -> overlays.topicsOpen.value = false
                interactions.detailsFor.value != null -> interactions.detailsFor.value = null
                interactions.repliesFor.value != null -> interactions.repliesFor.value = null
                interactions.selectedIds.value.isNotEmpty() ->
                    interactions.selectedIds.value = emptySet()
                interactions.replyTo.value != null -> interactions.replyTo.value = null
                interactions.openTopicId.value != null -> interactions.openTopicId.value = null
            }
        }
        // Harness only: a frame that already has a message being answered.
        LaunchedEffect(HarnessHooks.renderReplyToId) {
            HarnessHooks.renderReplyToId?.let { id ->
                interactions.replyTo.value = uiState.chatMessages.firstOrNull { it.id == id }
            }
        }
        // The composer's own height, measured: the thread's bottom padding is exactly the
        // room it takes, so the last message is never under it.
        val redLineHeight = remember { mutableIntStateOf(0) }
        val density = LocalDensity.current
            val fadeBandDp = 24.dp
    s.fullHeight = fullHeight
    s.menuFor = menuForState
    s.viewer = viewer
    s.shareContext = shareContext
    s.jumpTo = jumpTo
    s.copyText = copyText
    s.redLineHeight = redLineHeight
    s.fadeBandDp = fadeBandDp
}

