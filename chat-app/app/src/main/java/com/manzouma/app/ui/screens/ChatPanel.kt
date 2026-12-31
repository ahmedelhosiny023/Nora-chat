package com.manzouma.app.ui.screens

import com.manzouma.app.data.toArabicDigits

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd

import androidx.core.content.edit
import com.manzouma.app.data.ChatAttachment
import com.manzouma.app.data.ChatAttachmentKind
import com.manzouma.app.ui.icons.LocalIcons
import android.graphics.BitmapFactory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import com.manzouma.app.R
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.allAttachments
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.ui.ChatSlice
import com.manzouma.app.ui.components.rememberDecayFling
import com.manzouma.app.ui.components.ScrollMemory
import com.manzouma.app.ui.components.*
import com.manzouma.app.ui.theme.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.manzouma.app.chat.VoiceRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.manzouma.app.ui.components.UiMotion
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath



// The reply swipe's own numbers. Ahmed, ٢:٥٢ ص: «حساس جدًا» — one direction, and a real
// distance under the finger before anything happens.
//   REPLY_TRAVEL   128dp of finger travel before the reply fires. Signal fires at 64dp of
//                  the same travel, which is why the gesture read as a touch: at 64dp the
//                  finger has barely left where it started.
//   REPLY_DAMP_BEFORE  the bubble covers a third of the finger's distance, so the drag has
//                  weight from the first millimetre instead of the bubble running ahead of
//                  the finger, and the message's own text is never pushed off the screen.
//   REPLY_DAMP_AFTER   past the trigger the bubble stops dead: the finger keeps going and
//                  the bubble does not, which is the resistance he asked for.
//   REPLY_MAX_DX   the furthest the bubble itself travels, 44dp — enough to uncover the
//                  reply arrow and no more.
internal val REPLY_TRAVEL = 92.dp
/**
 * What a quoted message says on its own: its words, or — when it is a photo, a video, a
 * voice note or a file with no words — what it is. A quote with neither never draws, so a
 * reply cannot leave an empty box over the bubble or above the composer (Ahmed).
 */
private fun quoteLine(message: ChatMessage, lang: AppLanguage): String {
    val words = message.text.get(lang).trim()
    if (words.isNotEmpty()) return words
    return when (message.attachment?.kind) {
        ChatAttachmentKind.IMAGE -> BiText("صورة", "Photo").get(lang)
        ChatAttachmentKind.VIDEO -> BiText("فيديو", "Video").get(lang)
        ChatAttachmentKind.VOICE -> BiText("رسالة صوتية", "Voice note").get(lang)
        ChatAttachmentKind.FILE -> message.attachment.displayName.takeIf { it.isNotBlank() }
            ?: BiText("ملف", "File").get(lang)
        null -> ""
    }
}

internal const val REPLY_DAMP_BEFORE = 0.55f
internal const val REPLY_DAMP_AFTER = 0f
internal val REPLY_MAX_DX = 44.dp
// حبة الرياكشن بتنزل تحت حرف البالونة بالمقدار ده، والمساحة اللي بتتحجز تحتها
// مساوية له بالظبط (أحمد، ٧:٣٠ ص): مفيش تراكب ومفيش فراغ زيادة.
private val REACTION_BADGE_DROP = 9.dp
private val REACTION_BADGE_SPACE = 10.dp


/**
 * The chat page own commands, in one place: the page asks and the screen acts. One value
 * instead of sixteen parameters, and who does what does not change (١٧ ديسمبر).
 */
data class ChatActions(
    val onClose: () -> Unit,
    // «اربط» on the connections page: ask for a sign-in link and hand it to him.
    val onConnectAccount: (String) -> Unit = {},
    // «الأمان والأذونات»: the three permissions, the vault, and his machine.
    val onAllowPermission: (String) -> Unit = {},
    // The vault's pattern: set the first time, checked after that.
    val onVaultPattern: (List<Int>) -> Unit = {},
    val onNodeAddress: (String) -> Unit = {},
    val onNodeKey: (String) -> Unit = {},
    val onNodeTest: () -> Unit = {},
    val onOpenSecurity: () -> Unit = {},
    val onSendMessage: (String, String?) -> Unit,
    // A file he picked from the attach menu: the page hands it to the upload path.
    val onAttach: (android.net.Uri) -> Unit = {},
    // A voice note he just recorded, with how long it ran.
    val onVoice: (java.io.File, Long) -> Unit = { _, _ -> },
    // The photo he picks with the header's three dots: it becomes the chat own background.
    val onBackgroundPicked: (android.net.Uri) -> Unit = {},
    // «كلير شات»: the chat own clear; the model is the one that empties the thread.
    val onClearChat: () -> Unit = {},
    // Deleting from the media library: the file goes, the message keeps its place.
    val onDeleteMedia: (List<com.manzouma.app.data.MediaItem>) -> Unit = {},
    // A message with a file he staged from the library: the words he wrote on it.
    val onSendAttachment: (String, ChatAttachment, String?) -> Unit = { _, _, _ -> },
    // The page before the ones on screen: the model reads it from the store.
    val onLoadOlder: () -> Unit = {},
    // A message he writes while a topic is open joins that topic.
    val onSendInTopic: (String, String) -> Unit = { _, _ -> },
    // The search runs over the store, so it finds messages that were paged out.
    val onSearchChat: (String) -> Unit = {},
    val onLoadMoreSearch: () -> Unit = {},
    // The message own commands (Ahmed, ١٤ ديسمبر).
    val onDeleteForMe: (String) -> Unit = {},
    // «تراجع»: the message comes back after a delete, for five seconds (Ahmed, بند ٢٦).
    val onRestoreMessage: (ChatMessage) -> Unit = {},
    // «حذف الملف»: the attachment goes, the words stay (Ahmed, بند ٢٨).
    val onDeleteAttachment: (String) -> Unit = {},
    // بند ٦: تحويل الرسالة — نسخة منها في نفس الشات، ومكتوب فوقها من مين.
    val onForwardMessage: (ChatMessage) -> Unit = {},
    // «إعادة المحاولة»: رسالته اللي السحابة ما خدتهاش تروح تاني.
    val onRetryCloud: (ChatMessage) -> Unit = {},
    val onEditMessage: (String, String) -> Unit = { _, _ -> },
    // «تفكير عميق»: مفتاح في قائمة الهيدر، ضغطة تشغّله وضغطة تطفّيه.
    val onToggleDeep: () -> Unit = {},
    // «الذاكرة»: حذف حقيقة، واختيار فولدر الدريف اللي بتتخزن فيه.
    val onDeleteMemory: (String) -> Unit = {},
    val onDriveFolderPicked: (android.net.Uri) -> Unit = {},
    // «افتحي النسخة على الدريف»: the copy opens in his own Drive app.
    val onOpenDriveCopy: () -> Unit = {},
    // «التذكيرات»: حذف تذكير، والمنبّه بيتشال معه.
    val onDeleteReminder: (String) -> Unit = {},
    // «الأدوات»: إزالة أداة زي ما إضافتها بسيطة.
    val onRemoveTool: (String) -> Unit = {},
    // She asked for a page and the page opened: the request is spent.
    val onPageOpened: () -> Unit = {}
)

@Composable
fun ChatPanel(
    // The page's own open/close progress: the backdrop zooms with it.
    pageProgress: () -> Float = { 1f },
    uiState: ChatSlice,
    // Set when the panel was opened from a notification: the thread opens on that
    // message instead of jumping to the newest one.
    focusMessageId: String? = null,
    actions: ChatActions,

) {
    val s = rememberChatPageState(
        uiState = uiState,
        actions = actions,
        focusMessageId = focusMessageId,
        pageProgress = pageProgress
    )

    ChatBackdrop(uiState = uiState) {


        ChatThreadView(s = s)

        ChatModals(
            w = ModalsWiring(
                lang = s.lang,
                uiState = s.uiState,
                overlays = s.overlays,
                interactions = s.interactions,
                actions = s.actions,
                reactions = s.reactions,
                mediaStore = s.mediaStore,
                picks = ModalPicks(
                    onPickBackground = {
                        s.pickBackground.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickPhoto = {
                        s.pickImage.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickVideo = {
                        s.pickImage.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    onPickFile = { s.pickFile.launch(arrayOf("*/*")) }
                ),
                page = ModalPage(
                    fullHeightPx = s.fullHeight.intValue,
                    headerTopDp = if (s.redLineTopDp > 0.dp) s.redLineTopDp else 138.dp,
                    composerBottomDp = with(s.density) { s.composerHeight.intValue.toDp() } + 12.dp
                ),
                menu = s.menuFor,
                edits = ModalEdits(
                    onCopy = { text -> s.copyText(text) },
                    onEditText = { text -> s.draft.text.value = text },
                    onStar = { m ->
                        s.interactions.starred.value =
                            com.manzouma.app.data.StarStore.toggle(s.context, m.id)
                    },
                ),
                viewer = s.viewer,
                onJumpTo = { m -> s.jumpTo(m) }
            )
        )
    }
}

/** The room the time under a bubble keeps from the page's own edge. */
private val TIME_LABEL_MARGIN = 8.dp

/** The send arrow's cyan: the one Ahmed picked, and his bubble's own rim colour. */
internal val SEND_ARROW_COLOR = Color(0xFF35D6F2)



/** Everything a bubble is drawn from: the message and the page's state around it. */
internal data class BubbleState(
    val message: ChatMessage,
    val lang: AppLanguage,
    val showTail: Boolean,
    val reactions: com.manzouma.app.data.ChatReactionStore,
    val now: () -> Long = { 0L },
    val pageHeightPx: Int = 0,
    val dismissPickers: Int = 0,
    val quoted: ChatMessage? = null,
    val highlighted: Boolean = false,
    val searchWord: String = "",
    val topicReplies: Int = 0,
    val historyFor: String? = null,
    val selecting: Boolean = false,
    val selected: Boolean = false,
    // His words are being picked apart: the bubble lets the finger select inside it.
    val selectingText: Boolean = false,
    // الرسالة معلّمة بنجمة.
    val starred: Boolean = false,
    // رسالته ما وصلتش للسحابة: الفقاعة بتقولها وبتدي «إعادة».
    val failedCloud: Boolean = false,
    // Why it did not go through: a fact shown beside his own message.
    val failedReason: String? = null,
    val sendingLabel: String? = null,
    // رسالته لسه في السكة: الفقاعة بتقول «بيتبعت…» في نفس مكان كلمة الوقت
    // (أحمد، ١٨ ديسمبر: مفيش رد من عندنا، بس برضه مايفضلش من غير كلمة).
    val sending: Boolean = false
)

/** Everything a bubble can ask the page to do: one place, so the bubble itself stays small. */
internal data class BubbleCallbacks(
    val onOpenMenu: (ChatMessage, () -> androidx.compose.ui.geometry.Rect) -> Unit = { _, _ -> },
    val onDismissMenu: () -> Unit = {},
    val onReply: (ChatMessage) -> Unit = {},
    val onOpenQuoted: (ChatMessage) -> Unit = {},
    val onOpenMedia: (ChatAttachment) -> Unit = {},
    val onOpenAlbum: (List<ChatAttachment>, Int) -> Unit = { _, _ -> },
    val onOpenTopic: (() -> Unit)? = null,
    val onToggleHistory: (String) -> Unit = {},
    val onCopy: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onDeleteForMe: () -> Unit = {},
    val onSelect: () -> Unit = {},
    // «تحديد نص»: the bubble hands its words to the finger to pick apart (بند ٢٢).
    val onSelectText: () -> Unit = {},
    // «تحويل»: a copy of the message lands in this thread (بند ٦).
    val onForward: () -> Unit = {},
    // «تفاصيل»: وقت الرسالة الكامل وحالتها ومرفقها.
    val onDetails: () -> Unit = {},
    // النجمة: علامة على الرسالة في المفضلة.
    val onStar: () -> Unit = {},
    val onRetryCloud: () -> Unit = {},
    val onToggleSelected: () -> Unit = {}
)




/** The small picture a quote shows: the photo itself or one frame of its video, if any. */
@Composable
private fun rememberQuotedThumb(quoted: ChatMessage?): ImageBitmap? =
    quoted?.let { q ->
        val qAtt = q.attachment
        when {
            q.deletedForAll || q.deletedForMe -> null
            qAtt?.kind == ChatAttachmentKind.IMAGE -> rememberChatImage(qAtt.path)
            qAtt?.kind == ChatAttachmentKind.VIDEO -> rememberVideoFrame(qAtt.path)
            else -> null
        }
    }

/** What a bubble keeps across recompositions: its reaction, its motion and its measurements. */
/** The bubble's motion: its arrival, its press, and the drag that starts a reply. */
private class BubbleMotion(
    val dragX: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    val swipeProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    val swipeShown: () -> Float,
    val shownTravel: () -> Float,
    val pulse: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    val enter: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    val enterAlpha: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>
)

/** Where the bubble sits and what it carries: its reaction, its box and its edge. */
private class BubbleVisuals(
    val reaction: String?,
    val rectHolder: Array<androidx.compose.ui.geometry.Rect>,
    val stillRect: androidx.compose.runtime.MutableState<androidx.compose.ui.geometry.Rect?>,
    val bubbleWidthPx: androidx.compose.runtime.MutableIntState,
    val bubbleTopPx: androidx.compose.runtime.MutableIntState,
    val timeAlignment: Alignment.Horizontal,
    val rtl: Boolean,
    val motion: BubbleMotion
)

/**
 * The bubble's own state, held once per row: the reaction on it, the drag towards a reply,
 * its arrival, and where it sits. One function, so [ChatBubble] is the shape of the bubble
 * and nothing else (أحمد، ١٧ ديسمبر).
 */
@Composable
private fun rememberBubbleVisuals(
    state: BubbleState,
    callbacks: BubbleCallbacks,
    isNora: Boolean
): BubbleVisuals {
        val reaction = state.reactions.reactionFor(state.message.id)
            ?: if (HarnessHooks.renderReactionFor == state.message.id) "\u2764\uFE0F" else null
        // The menu belongs to the page now, not to this row. The bubble only reports where
        // it sits, and a still opens the menu on the bubble it names.
        // Held, not observed: where the bubble sits is written on every layout, and a
        // state that the page watched would recompose the bubble on every scroll frame.
        val rectHolder = remember { arrayOf(androidx.compose.ui.geometry.Rect.Zero) }
        // A still is the one case that has to see it, so it is the one case that watches it.
        val stillRectState = remember {
            mutableStateOf<androidx.compose.ui.geometry.Rect?>(
                if (HarnessHooks.renderBubbleMenuFor == state.message.id) {
                    androidx.compose.ui.geometry.Rect.Zero
                } else {
                    null
                }
            )
        }
        var stillRect by stillRectState
        LaunchedEffect(stillRect) {
            val rect = stillRect
            if (rect != null && rect != androidx.compose.ui.geometry.Rect.Zero) {
                callbacks.onOpenMenu(state.message) { rectHolder[0] }
            }
        }
        // How far the bubble has been dragged towards a reply, and how far the drag has
        // come towards the trigger (0 to 1). The arrow reads the second one.
        val dragX = remember { Animatable(0f) }
        val swipeProgress = remember { Animatable(0f) }
        // A still cannot swipe: a render can ask for the gesture part-way through, so the
        // arrow and the bubble's travel can be photographed instead of described.
        // Read where it is drawn, not here: the drag runs a frame at a time, and a value
        // read in the composition recomposed the whole bubble on every frame of the swipe
        // (١٧ ديسمبر).
        val swipeShown: () -> Float = {
            if (HarnessHooks.renderSwipeFor == state.message.id) {
                HarnessHooks.renderSwipeProgress
            } else {
                swipeProgress.value
            }
        }
        // How far the bubble has actually travelled, from either the finger or a render:
        // the same number drives the bubble and the reply arrow it uncovers, so the arrow
        // always sits in the gap the bubble has just left.
        val bubbleDensity = androidx.compose.ui.platform.LocalDensity.current
        val shownTravel: () -> Float = {
            if (HarnessHooks.renderSwipeFor == state.message.id) {
                with(bubbleDensity) { REPLY_TRAVEL.toPx() } * REPLY_DAMP_BEFORE * swipeShown()
            } else {
                dragX.value
            }
        }
        // The bubble's own width in pixels, read as it is laid out.
        val bubbleWidthPx = remember { mutableIntStateOf(0) }
        // Where the bubble sits on the page, so its menu opens towards the room.
        val bubbleTopPx = remember { mutableIntStateOf(0) }
        val pulse = remember { Animatable(1f) }
        // The bubble answers a finger the way every other control does: a small dip on the
        // press spring, back on release. The long press still opens the reactions.
        // A bubble that has already arrived starts settled: the saved flag survives the row
        // leaving the screen, so a bubble scrolled back into view must not start at zero
        // alpha and wait for an animation that will never run.
        var hasEntered by rememberSaveable(state.message.id) { mutableStateOf(false) }
        val enter = remember {
            Animatable(if (hasEntered || !UiMotion.enabled) 1f else 0f)
        }
        val enterAlpha = remember {
            Animatable(if (hasEntered || !UiMotion.enabled) 1f else 0f)
        }
        LaunchedEffect(state.message.id) {
            if (!hasEntered && UiMotion.enabled) {
                enter.snapTo(0f)
                enterAlpha.snapTo(0f)
                launch { enterAlpha.animateTo(1f, tween(Motion.BUBBLE_FADE_MS)) }
                enter.animateTo(1f, Motion.bubbleEnter())
                hasEntered = true
            }
        }
        // The bubble and its time: the time is outside the glass, under the bubble and
        // against the same edge the bubble sits on, so it belongs to the message without
        // being drawn inside it.
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val timeAlignment = when {
            isNora && rtl -> Alignment.End      // Nora's bubble sits left: the time goes left
            isNora -> Alignment.Start
            rtl -> Alignment.Start               // his bubble sits right: the time goes right
            else -> Alignment.End
        }
        return BubbleVisuals(
            reaction = reaction,
            rectHolder = rectHolder,
            stillRect = stillRectState,
            bubbleWidthPx = bubbleWidthPx,
            bubbleTopPx = bubbleTopPx,
            timeAlignment = timeAlignment,
            rtl = rtl,
            motion = BubbleMotion(
                dragX = dragX,
                swipeProgress = swipeProgress,
                swipeShown = swipeShown,
                shownTravel = shownTravel,
                pulse = pulse,
                enter = enter,
                enterAlpha = enterAlpha
            )
        )
}

@Composable
internal fun ChatBubble(
    state: BubbleState,
    callbacks: BubbleCallbacks,
    // The width the thread gives a row: 78% of it is the widest a bubble may be.
    rowWidth: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
    // A tag on the bubble's own row, so a test can measure where it sits on the page.
    modifier: Modifier = Modifier
) {
    val isNora = state.message.isFromNora
    // A photo or a video fills its bubble; everything else is a bubble with words in it.
    val mediaOnly = state.message.attachment?.kind == ChatAttachmentKind.IMAGE ||
        state.message.attachment?.kind == ChatAttachmentKind.VIDEO
    // Nora's messages sit on the left and his own on the right, in both languages. Both
    // sides use the composer bar's own shape (the glass pill) and differ only in colour:
    // his take the bar's colours, Nora's a violet-tinted glass.
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isNora) Arrangement.Absolute.Left else Arrangement.Absolute.Right
    ) {
        // One flat colour per side, the bubble's own: no vertical gradient any more.
        // Ahmed, ١٣ ديسمبر: «شيل التدرّج، خليها لون واحد مسطّح». The alpha is the average
        // of the two stops it used to run between, so the bubble keeps its weight.
        val fill = if (isNora) {
            // Nora's side is graphite, not violet: a warm neutral grey dark enough to
            // carry white text, at an alpha high enough that a light photo cannot wash it
            // out and a dark one cannot swallow it.
            Color(0xFF3C434A).copy(alpha = 0.94f)
        } else {
            Color(0xFF0C2230).copy(alpha = 0.83f)
        }

        // The bubble grows out of the composer's own circle on its side: his from the
        // mic/send circle at the right, Nora's from the plus circle at the left.
        // The bubble's arrival, the way a message lands in iMessage: it swells from 86% on
        // a spring, and it is fully there in the first 120 ms while the swell is still
        // travelling. Two values, both drawn on a layer, so nothing is laid out per frame.
        // The reaction on this message, and the picker it opens: both live in this bubble,
        // so a long press never recomposes the list.
        val v = rememberBubbleVisuals(state, callbacks, isNora)
        val haptic = LocalHapticFeedback.current
        val linkContext = androidx.compose.ui.platform.LocalContext.current
        val bubbleScope = rememberCoroutineScope()
        // The room the thread gives this bubble, measured at the bubble instead of read off
        // the screen: 78% of that room at most (Ahmed, ١٤ ديسمبر).
        Box(modifier = Modifier.fillMaxWidth()) {
        // The room the bubble may take. Dp.Unspecified times 0.78 is not a number, and a
        // widthIn(max = NaN) silently drops the cap: the words then lay out at their own
        // intrinsic width and paint past the bubble's edge. A short message hid it; a long
        // one and a URL did not. So the room is always a real number.
        val screenRoom = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
        val room = if (rowWidth != androidx.compose.ui.unit.Dp.Unspecified &&
            rowWidth.value.isFinite() && rowWidth > 0.dp
        ) {
            rowWidth
        } else {
            screenRoom - 24.dp
        }
        val bubbleMaxWidth = room * 0.78f
        // A message that carries a code box or a quote is a tall block: the capsule's
        // corners (half the height) would cut into what sits inside, so its corners are
        // capped like a media bubble's.
        val carriesBlocks = remember(state.message.text) {
            messageBlocks(state.message.text.get(state.lang)).any { it !is MessageBlock.Words }
        }
        Column(
            horizontalAlignment = v.timeAlignment,
            // The time fades in with the bubble instead of being there before it.
            modifier = Modifier
                .fillMaxWidth()
                // مساحة تحت البالونة قد حبة الرياكشن بالظبط، فالرسالة اللي تحتها
                // بتتزحزح بالمقدار ده بدل ما الحبة تتراكب عليها.
                .padding(bottom = if (v.reaction != null) REACTION_BADGE_SPACE else 0.dp)
                .graphicsLayer { alpha = v.motion.enterAlpha.value }
        ) {
            Box(
                modifier = Modifier
                    // Never narrower than this: a short message must still read as a
                    // capsule, not as a vertical oval. Never wider than the room the thread
                    // actually gives it, which is measured at the bubble below (Ahmed).
                    .widthIn(min = 80.dp, max = bubbleMaxWidth)
                    // The bubble's own node: its width can then be measured against the
                    // thread's, since the row it sits in is always the full width.
                    .testTag("chat_bubble_body_${state.message.id}")
                    // Its own width, so the menu that hangs under it can line up with the
                    // bubble's edge instead of hanging off the screen.
                    .onSizeChanged { v.bubbleWidthPx.intValue = it.width }
                    .onGloballyPositioned {
                        v.bubbleTopPx.intValue = it.positionInRoot().y.toInt()
                        val rect = it.boundsInRoot()
                        v.rectHolder[0] = rect
                        if (v.stillRect.value != null) v.stillRect.value = rect
                    }
                    // The bubble is painted instead of clipped: the tail grows out of the
                    // corner past the bubble's own box, and a clip would cut it off.
                    .bubbleSurface(
                        isNora = isNora,
                        showTail = state.showTail,
                        mediaOnly = mediaOnly,
                        carriesBlocks = carriesBlocks,
                        highlighted = state.highlighted,
                        selected = state.selected,
                        fill = fill
                    )
            // The reply arrow the swipe uncovers, on the leading edge, on the left. It is
            // drawn from the bubble's own scope: that scope may draw past the bubble's
            // bounds (the halo already does), and the bubble's glass is translucent, so an
            // arrow placed under it would ghost through the words instead of being uncovered.
            .drawSwipeArrow { v.motion.swipeShown() }
                    .bubbleGestures(
                        message = state.message,
                        rect = { v.rectHolder[0] },
                        onOpenMenu = callbacks.onOpenMenu,
                        onDismissMenu = callbacks.onDismissMenu,
                        selecting = state.selecting,
                        onToggleSelected = callbacks.onToggleSelected,
                        onOpenTopic = callbacks.onOpenTopic,
                        bubbleScope = bubbleScope,
                        dragX = v.motion.dragX,
                        swipeProgress = v.motion.swipeProgress,
                        onReply = callbacks.onReply,
                        haptic = haptic
                    )
                    .graphicsLayer {
                        val p = v.motion.enter.value
                        // Anchored on the bubble's own bottom corner, on the side it hangs
                        // from: it grows out of its tail, not out of its middle.
                        transformOrigin = TransformOrigin(if (isNora) 0f else 1f, 1f)
                        val grow = Motion.BUBBLE_ENTER_SCALE +
                            (1f - Motion.BUBBLE_ENTER_SCALE) * p
                        // The light answer when a reaction lands on it.
                        // The swipe carries the bubble with the finger.
                        translationX = v.motion.shownTravel()
                        scaleX = grow * v.motion.pulse.value
                        scaleY = grow * v.motion.pulse.value
                    }
                    // A photo or a video is the bubble: no padding at all, so the picture
                    // meets the outline instead of sitting in a frame inside it. Text,
                    // voice notes and files keep the words' own padding.
                    .padding(
                        // Room for the text inside its own rectangle: a long paragraph wraps
                        // and breathes instead of touching the edge (his decision, 30 Dec).
                        horizontal = if (mediaOnly) 0.dp else 16.dp,
                        vertical = if (mediaOnly) 0.dp else 10.dp
                    )
            ) {
                // What he sent, if anything: the photo itself, a frame of the video, the
                // file's name, or a voice note with its length and a play control.
                // The bubble's own column: the quote, the attachment and the words stack,
                // and the reaction picker stays anchored on the bubble itself.
                val quotedThumb = rememberQuotedThumb(state.quoted)
                // بند ٢٢: لما «تحديد نص» يتطلب، الكلام بيسيب نفسه للصباع يحدد منه
                // وياخد نسخة، زي أي نص عادي. غير كده الفقاعة زي ما هي بالحرف.
                // The words are clamped to the bubble's own width, so the layout and the
                // painted shape are the same number. Without this a long message laid its
                // text out wider than the bubble and painted past its edge.
                Column(modifier = Modifier.widthIn(max = bubbleMaxWidth)) {
                    BubbleWords(
                        state = state,
                        callbacks = callbacks,
                        mediaOnly = mediaOnly,
                        quotedThumb = quotedThumb,
                        linkContext = linkContext
                    )
                }

                // The six quick reactions, over the bubble: a long press brings them up on
                // the bubble's own spring, and nothing is laid out again for them.

                // The reaction itself, a small badge on the bubble's own edge.
                if (v.reaction != null) {
                    // On the bubble's own outer edge, the side its tail hangs from, in
                    // both languages: his bubbles sit right, hers left.
                    BubbleReactionBadge(
                        reaction = v.reaction,
                        onRight = !isNora,
                        rtl = v.rtl,
                        messageId = state.message.id
                    )
                }
            }
        // The time, outside the bubble, under it and against its own edge (Ahmed).
        BubbleTimeRow(
            message = state.message,
            lang = state.lang,
            now = state.now,
            topicReplies = state.topicReplies,
            hasOpenTopic = callbacks.onOpenTopic != null,
            starred = state.starred,
            failedCloud = state.failedCloud,
            failedReason = state.failedReason,
            sendingLabel = state.sendingLabel,
            sending = state.sending,
            onRetryCloud = callbacks.onRetryCloud,
            onClear = callbacks.onDeleteForMe
        )
        }
        }
    }
}



/** One row of the bubble's own menu: the words, in the app's glass, with its press. */
@Composable
private fun MessageAction(
    ar: String,
    en: String,
    tag: String,
    color: Color,
    // اللغة بتيجي من الصفحة: القائمة كانت ثابتة على العربي فتفضل عربي في وضع الإنجليزي
    // (audit، ١٨ ديسمبر).
    lang: AppLanguage,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (lang == com.manzouma.app.data.AppLanguage.AR) ar else en,
            style = MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}

/** What a file is, in one word, for the reply strip and the quote. */
private fun kindWord(att: ChatAttachment, lang: AppLanguage): String = when (att.kind) {
    ChatAttachmentKind.IMAGE -> BiText("صورة", "Photo").get(lang)
    ChatAttachmentKind.VIDEO -> BiText("فيديو", "Video").get(lang)
    ChatAttachmentKind.VOICE -> BiText("رسالة صوتية", "Voice note").get(lang)
    ChatAttachmentKind.FILE -> BiText("ملف", "File").get(lang)
}

/** A library item as a chat file. A link is words, not a file, so it has none. */
internal fun com.manzouma.app.data.MediaItem.toChatAttachment(): ChatAttachment? =
    when (kind) {
        com.manzouma.app.data.MediaKind.IMAGE -> ChatAttachment(ChatAttachmentKind.IMAGE, path, name)
        com.manzouma.app.data.MediaKind.VIDEO -> ChatAttachment(ChatAttachmentKind.VIDEO, path, name)
        com.manzouma.app.data.MediaKind.VOICE ->
            ChatAttachment(ChatAttachmentKind.VOICE, path, name, durationMs)
        com.manzouma.app.data.MediaKind.FILE -> ChatAttachment(ChatAttachmentKind.FILE, path, name)
        com.manzouma.app.data.MediaKind.LINK -> null
    }

/**
 * The reply, as one control: a small strip on the composer's own edge, with the picture
 * itself when he is answering one, a tap that goes to the message it answers, and an X
 * that drops it (Ahmed, ١٤ ديسمبر — «زي واتساب بالظبط»).
 */
@Composable
internal fun ReplyStrip(
    quoted: ChatMessage?,
    staged: ChatAttachment?,
    lang: AppLanguage,
    onCancel: () -> Unit,
    onJump: () -> Unit
) {
    if (quoted == null && staged == null) return
    val att = staged ?: quoted?.attachment
    val label = when {
        staged != null -> BiText("هترد بـ", "Sending").get(lang) + " " +
            kindWord(staged, lang)
        quoted?.isFromNora == true -> BiText("بترد على نورا", "Replying to Nora").get(lang)
        else -> BiText("بترد على رسالتك", "Replying to your message").get(lang)
    }
    val line = if (staged != null) {
        staged.displayName.ifBlank { kindWord(staged, lang) }
    } else {
        quoteLine(quoted!!, lang)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
            .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            // A tap goes to the message it answers, the way a tap on a reply does in
            // WhatsApp. With a library item staged there is nothing to go to.
            .springPressable(enabled = quoted != null) { onJump() }
            .padding(end = 6.dp)
            .heightIn(min = 46.dp)
            .testTag("reply_strip"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .background(Color(0xFF35D6F2), RoundedCornerShape(2.dp))
        )
        Spacer(modifier = Modifier.width(8.dp))
        // The picture itself, not the word «صورة» (Ahmed).
        if (att != null && (att.kind == ChatAttachmentKind.IMAGE || att.kind == ChatAttachmentKind.VIDEO)) {
            val thumb = rememberChatImage(att.path)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = kindWord(att, lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF35D6F2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .springPressable { onCancel() }
                .testTag("cancel_reply"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LocalIcons.Close,
                contentDescription = BiText("إلغاء الرد", "Cancel reply").get(lang),
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}


@Composable
internal fun AttachMenuItem(
    label: String,
    tag: String,
    onPick: () -> Unit,
    // A row that is a state, not a command: «تفكير عميق» while it is on reads brighter.
    accent: Boolean = false
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .springPressable(onClick = onPick)
            .testTag(tag)
            // Tighter rows since the menu grew by one: nine rows stay over the empty part
            // of the page instead of the last one sitting on the thread behind it.
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (accent) Color(0xFF35D6F2) else Color.White
        )
    }
}

@Composable
internal fun ComposerGlassCircle(
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    testTag: String,
    // The mic reads the whole press itself (a hold, with the permission in the middle of
    // it), so its disc is drawn without a click of its own: a clickable child consumed the
    // finger's down before the mic ever saw it, and the mic never started (Ahmed).
    // Placement only: the header's two circles are the composer's own, and the page
    // aligns them without wrapping them in another box.
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    // The press the caller is drawing, when the circle has no interaction of its own.
    pressedBy: Boolean = false,
    content: @Composable () -> Unit
) {
    // The press, made visible (Ahmed could not feel 0.96): the disc dips to 0.92, its
    // frost brightens and a lit ring comes up on its rim, so the finger gets an answer it
    // can see as well as feel.
    val interaction = remember { MutableInteractionSource() }
    val held by interaction.collectIsPressedAsState()
    val pressed = pressedBy || held || HarnessHooks.renderCirclesPressed
    // Held as state, not read here: the frost it brightens is drawn, so the ninety
    // milliseconds of the press used to recompose the whole circle on every frame (١٧ ديسمبر).
    val lit = animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(90),
        label = "circle_lit"
    )
    val dip by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 1200f),
        label = "circle_dip"
    )
    Box(
        modifier = modifier
            .size(size)
            // The same raised glass every other control in the app carries: a soft drop
            // shadow under the disc, a vertical frost over it, and the lit rim on top.
            // A flat fill with a rim read as a drawn circle, not as a button.
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(CircleShape)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.22f + 0.30f * lit.value),
                        0.5f to Color(0xFF0B1220).copy(alpha = 0.22f + 0.12f * lit.value),
                        1f to Color.Black.copy(alpha = 0.30f)
                    )
                )
            }
            // The app's one press, on this circle's own outline: the same dip and the same
            // lit ring every other control carries.
            // الضغط المرئي على القرص نفسه: ينزل لـ0.88 ويرجع، ومصدر التفاعل هو نفس
            // مصدر اللمس فالقراءة والحركة حاجة واحدة.
            .graphicsLayer {
                scaleX = dip
                scaleY = dip
            }
            .then(
                if (interactive) {
                    Modifier.springPressable(
                        pressGlow = size / 2,
                        onClick = onClick,
                        interactionSource = interaction
                    )
                } else {
                    Modifier
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        GlassRimGlow(cornerRadius = size / 2, compact = true)
        content()
    }
}

/**
 * The bubble outline, matched to the reference frame: the body is a full capsule (its
 * corner radius half its height) and the tail grows out of the bottom outer corner as
 * part of the same outline, so there is no seam where they meet. The tail leaves the
 * bottom edge, sweeps out past the side and comes to a sharp point level with the bottom
 * line, and its outer edge curves back up into the side of the capsule. Mirrored for
 * Nora's side, and drawn only on the bottom bubble of a run from the same side.
 */
internal fun bubblePath(
    w: Float,
    h: Float,
    tailOnRight: Boolean,
    withTail: Boolean,
    // 0 keeps the capsule every text bubble has. A media bubble names its own radius.
    maxCornerPx: Float = 0f
): androidx.compose.ui.graphics.Path {
    val path = androidx.compose.ui.graphics.Path()
    // Half the height is the capsule; the guard keeps a bubble that is taller than it is
    // wide from asking for a corner bigger than the bubble itself.
    val capsule = minOf(h / 2f, w / 2f)
    // A bubble that carries a photo or a video is a rounded rectangle, not a stadium: a
    // capsule's corners on a tall bubble leave no straight edge, and the picture inside it
    // poked out at the corners. Text bubbles keep the capsule, pixel for pixel.
    val r = if (maxCornerPx > 0f) minOf(maxCornerPx, capsule) else capsule

    if (!withTail) {
        path.addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, r, r))
        return path
    }

    // Tail geometry, measured off the reference and kept in proportion to r.
    val tipOut = r * 0.38f      // how far the point reaches past the side
    val tipUp = r * 0.08f       // how far above the bottom line the point sits
    val sideRoot = r * 0.58f    // where the outer edge leaves the side
    val bottomRoot = r * 0.48f  // where the inner edge leaves the bottom edge

    if (tailOnRight) {
        path.moveTo(r, 0f)
        path.lineTo(w - r, 0f)
        path.arcTo(androidx.compose.ui.geometry.Rect(w - 2f * r, 0f, w, 2f * r), -90f, 90f, false)
        path.lineTo(w, h - sideRoot)
        path.cubicTo(
            w + tipOut * 0.04f, h - sideRoot * 0.25f,
            w + tipOut * 0.70f, h - tipUp * 1.25f,
            w + tipOut, h - tipUp
        )
        path.cubicTo(
            w - r * 0.05f, h - tipUp * 0.45f,
            w - bottomRoot * 0.85f, h - tipUp * 0.06f,
            w - bottomRoot, h
        )
        path.lineTo(r, h)
        path.arcTo(androidx.compose.ui.geometry.Rect(0f, h - 2f * r, 2f * r, h), 90f, 90f, false)
        path.lineTo(0f, r)
        path.arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, 2f * r, 2f * r), 180f, 90f, false)
    } else {
        path.moveTo(w - r, 0f)
        path.lineTo(r, 0f)
        path.arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, 2f * r, 2f * r), -90f, -90f, false)
        path.lineTo(0f, h - sideRoot)
        path.cubicTo(
            -tipOut * 0.04f, h - sideRoot * 0.25f,
            -tipOut * 0.70f, h - tipUp * 1.25f,
            -tipOut, h - tipUp
        )
        path.cubicTo(
            r * 0.05f, h - tipUp * 0.45f,
            bottomRoot * 0.85f, h - tipUp * 0.06f,
            bottomRoot, h
        )
        path.lineTo(w - r, h)
        path.arcTo(androidx.compose.ui.geometry.Rect(w - 2f * r, h - 2f * r, w, h), 90f, -90f, false)
        path.lineTo(w, r)
        path.arcTo(androidx.compose.ui.geometry.Rect(w - 2f * r, 0f, w, 2f * r), 0f, -90f, false)
    }
    path.close()
    return path
}

/** What he sent, drawn inside the bubble. Every path is a file in the app's own storage. */
@Composable
private fun ChatAttachmentView(
    att: ChatAttachment,
    lang: AppLanguage,
    // A tap on a picture opens it full screen (Ahmed).
    onOpen: () -> Unit = {}
) {
    when (att.kind) {
        ChatAttachmentKind.IMAGE -> PhotoAttachment(att = att, lang = lang, onOpen = onOpen)
        ChatAttachmentKind.VIDEO -> VideoAttachment(att = att, lang = lang, onOpen = onOpen)
        ChatAttachmentKind.FILE ->
            // A sound file is a sound file: it plays inside the thread with the same
            // controls as a voice note — play, stop, drag to any point, and its length —
            // instead of waiting for him to download it first (Ahmed، ١٤ ديسمبر).
            if (isAudioFile(att.displayName.ifBlank { att.path })) {
                VoiceNoteRow(att, lang)
            } else {
                FileRow(att, lang)
            }
        ChatAttachmentKind.VOICE -> VoiceNoteRow(att, lang)
    }
}

/** The picture itself, or its body while it is being read, or its name when it cannot be. */
@Composable
private fun PhotoAttachment(att: ChatAttachment, lang: AppLanguage, onOpen: () -> Unit) {
        val bitmap = rememberChatImage(att.path)
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = att.displayName.ifBlank {
                    BiText("صورة", "Photo").get(lang)
                },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(210.dp)
                    .heightIn(min = 120.dp, max = 260.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .springPressable { onOpen() }
                    .testTag("chat_photo_${att.displayName}")
            )
        } else if (imageUnreadable(att.path)) {
            AttachmentLine(BiText("صورة", "Photo").get(lang))
        } else {
            // Still being read: the body it will fill, so the bubble does not jump.
            Box(
                modifier = Modifier
                    .width(210.dp)
                    .height(140.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0C2230).copy(alpha = 0.45f))
                    .testTag("chat_photo_loading_${att.displayName}")
            )
        }
}

/** The video's cover, its length, and the player that opens in place when it plays. */
@Composable
private fun VideoAttachment(att: ChatAttachment, lang: AppLanguage, onOpen: () -> Unit) {

        val frame = rememberVideoFrame(att.path)
        // The video plays here, in its own bubble, with the system's own bar under it:
        // play, drag to any point, and the length. The arrow plays it in place; a tap
        // anywhere else on the cover still opens the full screen (Ahmed, بند ٨).
        var playing by remember(att.path) { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .width(210.dp)
                .height(140.dp)
                .clip(RoundedCornerShape(14.dp))
                // The cover's own dark glass: a video whose first frame cannot be read
                // still reads as a video, with the play arrow on the same body.
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0C2230).copy(alpha = 0.55f),
                            Color(0xFF05121B).copy(alpha = 0.70f)
                        )
                    )
                )
                // A tap on the video opens it, the way a tap on a picture does: the
                // bubble used to be a dead picture that opened nothing (Ahmed,
                // ١٤ ديسمبر: «مش بيفتح على تشغيل»).
                .springPressable { onOpen() }
                .testTag("chat_video_${att.displayName}"),
            contentAlignment = Alignment.Center
        ) {
            // How long the video is, on the cover itself (بند ٦٧). Read off the main
            // thread: opening the file is disk work, and it used to run inside the frame
            // that drew the bubble (review، ١٨ ديسمبر). The label appears exactly as it
            // did, one frame later at most.
            val length by produceState(initialValue = 0L, att.path) {
                value = withContext(Dispatchers.IO) { videoLengthMs(att.path) }
            }
            if (length > 0) {
                Text(
                    text = clockLabel((length / 1000).toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("chat_video_length_${att.displayName}")
                )
            }
            if (playing) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.widget.VideoView(ctx).apply {
                            setVideoPath(att.path)
                            setOnPreparedListener { player ->
                                player.isLooping = false
                                start()
                            }
                            setOnCompletionListener { playing = false }
                            setMediaController(
                                android.widget.MediaController(ctx).also { mc ->
                                    mc.setAnchorView(this)
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_video_inline_${att.displayName}")
                )
            } else {
                if (frame != null) {
                    Image(
                        bitmap = frame,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .springPressable { playing = true }
                        .testTag("chat_video_play_inline_${att.displayName}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = BiText("فيديو", "Video").get(lang),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
}

/**
 * A menu of the chat's own: the app's glass panel, opened by a button and sitting on that
 * button's side, with the page dimmed just enough to read it and a tap outside to close.
 */
@Composable
internal fun ChatGlassMenu(
    alignment: Alignment,
    onDismiss: () -> Unit,
    topPadding: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
    // Which way the panel travels out of its button: the dots' menu comes down, the +
    // menu rises. Same panel, same timing, opposite direction (Ahmed).
    dropDown: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val appear = remember {
        androidx.compose.animation.core.Animatable(if (HarnessHooks.renderStatic) 1f else 0f)
    }
    LaunchedEffect(Unit) {
        if (HarnessHooks.renderStatic) return@LaunchedEffect
        appear.animateTo(
            1f,
            androidx.compose.animation.core.spring(
                dampingRatio = 0.82f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
            )
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .testTag("chat_menu_overlay")
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .align(alignment)
                .padding(start = 10.dp, end = 10.dp, top = topPadding, bottom = bottomPadding)
                // As wide as its words, not as wide as the page: a short menu of four
                // short lines was stretching across the screen and reading as an empty
                // panel (Ahmed).
                .width(androidx.compose.foundation.layout.IntrinsicSize.Max)
                // Named so a test can measure where the panel actually landed, not where it
                // was meant to land.
                .testTag("chat_menu_panel")
                .widthIn(min = 148.dp, max = 240.dp)
                .graphicsLayer {
                    val p = appear.value
                    alpha = p.coerceIn(0f, 1f)
                    // Out of the button, not out of nowhere: it slides from the button's
                    // side while it fades in.
                    val travel = 14.dp.toPx()
                    translationY = if (dropDown) -travel * (1f - p) else travel * (1f - p)
                    scaleX = 0.96f + 0.04f * p
                    scaleY = 0.96f + 0.04f * p
                }
                .pointerInput(Unit) { detectTapGestures { } },
            cornerRadius = 18.dp,
            rimGlow = true,
            // A panel, not a row: the wide sheen would read as a stray arc.
            sheen = false
        ) {
            Column(modifier = Modifier.padding(6.dp), content = content)
        }
    }
}

/** A small control inside the composer's bar: glass body, its own colour, the app's press. */
@Composable
internal fun ComposerPill(
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(50))
            .springPressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 1
        )
    }
}

/**
 * Seconds as «0:07». A running clock keeps Western digits on purpose: the Arabic zero is
 * a dot, and «٠٠:٠» read as «··:·» on the device (Ahmed).
 */
internal fun clockLabel(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(safe / 60, safe % 60)
}

/** A file the phone can play: it gets the player, not a line with a name on it. */
private fun isAudioFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return ext in setOf("m4a", "mp3", "wav", "aac", "ogg", "opus", "flac", "amr", "3gp")
}

/** A file that has nothing to show: its name, in the bubble's own words. */
@Composable
private fun AttachmentLine(name: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = LocalIcons.MenuBook,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            maxLines = 2
        )
    }
}

/** A voice note: tap to play, tap again to stop, with the length he recorded. */
@Composable
private fun VoiceNoteRow(att: ChatAttachment, lang: AppLanguage) {
    // Fixed left to right like the recording bar: button, wave, counter.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        VoiceNoteRowBody(att, lang)
    }
}

@Composable
private fun VoiceNoteRowBody(att: ChatAttachment, lang: AppLanguage) {
    var playing by remember(att.path) { mutableStateOf(false) }
    var positionMs by remember(att.path) { mutableIntStateOf(0) }
    var durationMs by remember(att.path) { mutableIntStateOf(att.durationMs.toInt()) }
    var prepared by remember(att.path) { mutableStateOf(false) }
    // The player is made on the first tap, not when the bubble is drawn: a thread of
    // voice notes must not open one player per row, and a bubble that is only read costs
    // nothing.
    var player by remember(att.path) { mutableStateOf<android.media.MediaPlayer?>(null) }
    DisposableEffect(att.path) {
        onDispose { runCatching { player?.release() }.onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt: a guarded call failed", it) } }
    }
    LaunchedEffect(playing) {
        while (playing) {
            positionMs = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(150)
        }
    }
    // The arrow is the control: a clickable row swallowed the drag, so the note could
    // not be moved forward or back (Ahmed, ١٤ ديسمبر).
    // Opening the file and preparing the player is disk work: it runs off the main thread
    // now, and the note still starts on the same tap (review، ١٨ ديسمبر).
    val prepareScope = rememberCoroutineScope()
    fun startPlaying(mp: android.media.MediaPlayer) {
        runCatching { mp.start() }
        .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt: the voice start failed", it) }
        // The speed he chose last time is the speed this one starts at.
        runCatching {
            mp.playbackParams = mp.playbackParams.setSpeed(voiceSpeedState.value)
        }.onFailure {
            android.util.Log.w("Manzouma", "ChatPanel.kt: the voice speed failed", it)
        }
        playing = true
    }
    val togglePlay: () -> Unit = {
        runCatching {
            val mp = player ?: android.media.MediaPlayer().also { player = it }
            when {
                playing -> {
                    mp.pause()
                    playing = false
                }
                prepared -> startPlaying(mp)
                else -> prepareScope.launch {
                    val ready = withContext(Dispatchers.IO) {
                        runCatching {
                            mp.setDataSource(att.path)
                            mp.prepare()
                        }.isSuccess
                    }
                    if (!ready) return@launch
                    durationMs = runCatching { mp.duration }.getOrDefault(durationMs)
                    mp.setOnCompletionListener {
                        playing = false
                        positionMs = 0
                        // The next voice note in the thread picks up from here.
                        VoicePlayback.finished.value = att.path
                    }
                    prepared = true
                    startPlaying(mp)
                }
            }
        }
        .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:VoiceNoteRowBody failed", it) }
    }
    LaunchedEffect(VoicePlayback.play.value) {
        if (VoicePlayback.play.value == att.path && !playing) {
            VoicePlayback.play.value = null
            togglePlay()
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            // The app's one press effect, like every other control.
            .testTag("chat_voice_toggle")
    ) {
        VoiceSpeedChip(lang = lang) { next ->
            runCatching {
                player?.let { it.playbackParams = it.playbackParams.setSpeed(next) }
            }
            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:VoiceNoteRowBody failed", it) }
        }
        val total = if (durationMs > 0) durationMs else 1
        VoiceNoteWave(
            att = att,
            positionMs = positionMs,
            total = total,
            onSeek = { f ->
                val target = (f * total).toInt().coerceIn(0, total)
                positionMs = target
                runCatching { player?.seekTo(target) }
                .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:VoiceNoteRowBody failed", it) }
            }
        )
        Text(
            text = clockLabel(if (playing || positionMs > 0) positionMs / 1000 else att.durationMs.toInt() / 1000),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.9f),
            // One line, always: with the room left over it used to wrap and draw «٠»
            // over «٢» as two rows (Ahmed's phone, ١٤ ديسمبر).
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 34.dp)
        )
        // The recording bar's own language: the round white button with the dark glyph, the
        // same wave (the note's own peaks), and the counter (Ahmed, ١٠:٣٥ ص).
        VoicePlayButton(playing = playing, lang = lang, onToggle = togglePlay)
    }
}

@Composable
private fun VoiceSpeedChip(lang: AppLanguage, onSpeedChosen: (Float) -> Unit) {
    // ١× / ١٫٥× / ٢×: the speed he picked, and it stays picked for the next note
    // (Ahmed, بند ٣٧).
    val speed = voiceSpeedState.value
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .springPressable {
                val next = when (voiceSpeedState.value) {
                    1f -> 1.5f
                    1.5f -> 2f
                    else -> 1f
                }
                voiceSpeedState.value = next
                onSpeedChosen(next)
            }
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("chat_voice_speed"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = when (speed) {
                1.5f -> if (lang == AppLanguage.AR) "١٫٥×" else "1.5x"
                2f -> if (lang == AppLanguage.AR) "٢×" else "2x"
                else -> if (lang == AppLanguage.AR) "١×" else "1x"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1
        )
    }
}

@Composable
private fun VoiceNoteWave(
    att: ChatAttachment,
    positionMs: Int,
    total: Int,
    onSeek: (Float) -> Unit
) {
    val peaks by produceState(
        initialValue = HarnessHooks.renderVoicePeaks,
        att.path
    ) {
        // A still has no decoder to read the file with, so the bars are handed in.
        if (HarnessHooks.renderVoicePeaks.isNotEmpty()) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            voicePeaks(att.path)
        }
    }
    VoiceWave(
        levels = peaks,
        progress = (positionMs.toFloat() / total).coerceIn(0f, 1f),
        modifier = Modifier
            .width(120.dp)
            .height(26.dp)
            .testTag("chat_voice_wave"),
        onSeek = onSeek
    )
}

@Composable
private fun VoicePlayButton(playing: Boolean, lang: AppLanguage, onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f))
            .springPressable(onClick = onToggle)
            .testTag("chat_voice_play"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (playing) LocalIcons.Stop else LocalIcons.PlayArrow,
            contentDescription = if (playing) {
                BiText("إيقاف", "Stop").get(lang)
            } else {
                BiText("تشغيل", "Play").get(lang)
            },
            tint = Color(0xFF0B1A24),
            // The play triangle's mass sits left of its box: nudge it right so it
            // reads centred in the circle, the same in both languages.
            modifier = Modifier
                .size(16.dp)
                .offset(x = if (playing) 0.dp else 1.dp)
        )
    }
}

/**
 * Where the voice notes have got to: the one that just ended, and the one the page wants
 * played next (Ahmed, بند ٧٦). A note that ends sets its own path; the page reads the
 * thread, finds the next voice note after it, and sets the one to play.
 */
internal object VoicePlayback {
    val finished = androidx.compose.runtime.mutableStateOf<String?>(null)
    val play = androidx.compose.runtime.mutableStateOf<String?>(null)
}

/** The speed he last chose for a voice note: it stays for the next one (Ahmed, بند ٣٧). */
private val voiceSpeedState = androidx.compose.runtime.mutableStateOf(1f)

/**
 * A file in the thread: its name, what kind it is and how big, and a press that opens it in
 * the app that reads it (Ahmed, بند ٣٢).
 */
@Composable
private fun FileRow(att: ChatAttachment, lang: AppLanguage) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val size = remember(att.path) {
        runCatching { java.io.File(att.path).length() }.getOrDefault(0L)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .springPressable {
                com.manzouma.app.data.ShareKit.openFile(context, att.path)
            }
            .padding(vertical = 2.dp)
            .testTag("chat_file_${att.displayName}")
    ) {
        Icon(
            imageVector = LocalIcons.MenuBook,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = att.displayName.ifBlank { BiText("ملف", "File").get(lang) },
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                maxLines = 1
            )
            val kind = com.manzouma.app.data.ShareKit.kindWord(att.displayName.ifBlank { att.path })
            val sizeText = com.manzouma.app.data.ShareKit.sizeLabel(size)
            Text(
                text = listOf(kind, sizeText).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1
            )
        }
    }
}

/** The peaks already read, by file: a note is decoded once, not on every frame. */
private val voicePeakCache = mutableMapOf<String, List<Float>>()

/**
 * The note's own shape: the file is decoded and cut into [buckets] peaks, so the bars are
 * the sound itself instead of a drawn icon (Ahmed, ١٤ ديسمبر). Runs off the main thread.
 */
private fun voicePeaks(path: String, buckets: Int = 30): List<Float> {
    voicePeakCache[path]?.let { return it }
    val peaks = runCatching {
        val extractor = android.media.MediaExtractor()
        extractor.setDataSource(path)
        var track = -1
        var format: android.media.MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                track = i
                format = f
                break
            }
        }
        if (track < 0 || format == null) return@runCatching emptyList<Float>()
        extractor.selectTrack(track)
        val mime = format.getString(android.media.MediaFormat.KEY_MIME)!!
        val codec = android.media.MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()
        val samples = mutableListOf<Float>()
        val info = android.media.MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var guard = 0
        while (!outputDone && guard < 20000) {
            guard++
            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(5_000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)
                    val n = if (buf != null) extractor.readSampleData(buf, 0) else -1
                    if (n < 0) {
                        codec.queueInputBuffer(
                            inIdx, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, n, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 5_000)
            if (outIdx >= 0) {
                val out = codec.getOutputBuffer(outIdx)
                if (out != null) {
                    out.position(info.offset)
                    out.limit(info.offset + info.size)
                    val shorts = out.asShortBuffer()
                    var peak = 0f
                    while (shorts.hasRemaining()) {
                        val v = kotlin.math.abs(shorts.get().toFloat() / 32768f)
                        if (v > peak) peak = v
                    }
                    samples += peak
                }
                codec.releaseOutputBuffer(outIdx, false)
                if (info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    outputDone = true
                }
            }
        }
        runCatching { codec.stop() }
        .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:voicePeaks failed", it) }
        runCatching { codec.release() }
        .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:voicePeaks failed", it) }
        runCatching { extractor.release() }
        .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:voicePeaks failed", it) }
        if (samples.isEmpty()) {
            emptyList()
        } else {
            val out = ArrayList<Float>(buckets)
            val per = (samples.size / buckets).coerceAtLeast(1)
            for (b in 0 until buckets) {
                val from = b * per
                val to = minOf(samples.size, from + per)
                var m = 0f
                for (i in from until to) if (samples[i] > m) m = samples[i]
                out += m.coerceIn(0.08f, 1f)
            }
            out
        }
    }.getOrDefault(emptyList())
    voicePeakCache[path] = peaks
    return peaks
}


/**
 * The pictures the thread has already read, kept between scrolls. Bounded by the bytes it
 * holds, not by a count: one full-screen photo is worth many thumbnails.
 */
private val chatImageFailures =
    androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

/** Read, and could not be: only then does the page say the picture is not there. */
internal fun imageUnreadable(path: String): Boolean = chatImageFailures[path] == true

internal val chatImageCache = object : android.util.LruCache<String, ImageBitmap>(24 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int =
        ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
}


/** The picture, read off the main thread, so a big camera file never stops the page. */
@Composable
internal fun rememberChatImage(path: String): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = chatImageCache.get(path), path) {
        // Already read once: it is handed over as it is, and nothing is read again.
        val cached = chatImageCache.get(path)
        if (cached != null) {
            value = cached
            return@produceState
        }
        // The decode runs off the main thread; the two bookkeeping writes come back to
        // the composition's own thread, so a picture that could not be read shows «صورة»
        // in the same frame instead of waiting for the next unrelated recomposition.
        val decoded = withContext(Dispatchers.IO) { decodeChatImage(path) }
        if (decoded != null) {
            chatImageCache.put(path, decoded)
            chatImageFailures.remove(path)
        } else {
            chatImageFailures[path] = true
        }
        value = decoded
    }
    return image
}

/** The video's cover frame, read the same way, on its own key. */
@Composable
private fun rememberVideoFrame(path: String): ImageBitmap? {
    val key = "v:$path"
    val image by produceState<ImageBitmap?>(initialValue = chatImageCache.get(key), path) {
        val cached = chatImageCache.get(key)
        if (cached != null) {
            value = cached
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            videoFrame(path)?.also { chatImageCache.put(key, it) }
        }
    }
    return image
}

/** The photo, downsampled to what the bubble can show, so a big camera file is cheap. */
private fun decodeChatImage(path: String): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 720) sample *= 2
    val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return@runCatching null
    // A camera photo carries the rotation in its EXIF instead of turning the pixels: read
    // it and turn the picture, or every photo taken upright shows sideways (review، ١٨ ديسمبر).
    val turned = exifTurned(path, decoded)
    turned.asImageBitmap()
}.onFailure {
    android.util.Log.w("Manzouma", "ChatPanel.kt: the bubble photo could not be decoded", it)
}.getOrNull()

/** One frame of the video, for the bubble's cover. */
private fun videoFrame(path: String): ImageBitmap? = runCatching {
    val retriever = android.media.MediaMetadataRetriever()
    retriever.setDataSource(path)
    val frame = retriever.getFrameAtTime(0)
    retriever.release()
    frame?.asImageBitmap()
}.onFailure {
    android.util.Log.w("Manzouma", "ChatPanel.kt: the video frame could not be read", it)
}.getOrNull()


/**
 * «سيرش في الشات»: one field and the messages that carry what he typed. Picking one closes
 * the box, carries the thread to it and marks it for a moment, so the eye finds it.
 */
@Composable
internal fun ChatSearchOverlay(
    uiState: ChatSlice,
    query: String,
    // The topic the thread is open on, when it is: the search can stay inside it (بند ٤٠).
    topicId: String? = null,
    hits: List<com.manzouma.app.data.ChatSearchHit> = emptyList(),
    hasMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onPick: (ChatMessage) -> Unit
) {
    val lang = uiState.language
    // The field's text lives in its own state now: the old value/onValueChange overload
    // is deprecated. What the page knows is still the same string, sent one edit at a
    // time, so the page's own 300ms debounce decides when the store is asked (بند ١٠).
    val field = androidx.compose.foundation.text.input.rememberTextFieldState(query)
    // The last text the two sides agreed on: it stops the page's echo of an edit from
    // being written back into the field and eating letters typed in the same frame.
    var agreed by remember { mutableStateOf(query) }
    LaunchedEffect(field) {
        androidx.compose.runtime.snapshotFlow { field.text.toString() }.collect { text ->
            if (text != agreed) {
                agreed = text
                onQueryChange(text)
            }
        }
    }
    // A change that did not come from the field (the page clearing it) is copied in.
    LaunchedEffect(query) {
        if (query != agreed) {
            agreed = query
            field.setTextAndPlaceCursorAtEnd(query)
        }
    }
    // What kind of result he wants, and whether to stay inside the open topic (بند ٣٩ و٤٠).
    var kinds by remember { mutableStateOf(setOf<String>()) }
    var inTopicOnly by remember { mutableStateOf(false) }
    // Who said it, and how far back (بند ٧٩).
    var fromNora by remember { mutableStateOf<String?>(null) }
    var periodDays by remember { mutableIntStateOf(0) }
    fun kindOf(message: ChatMessage): String =
        com.manzouma.app.data.searchKindOf(message)
    val nowMs = System.currentTimeMillis()
    // The chips are a function of their own (data/SearchFilter.kt), so what they leave on
    // screen is tested without drawing anything.
    val shown = com.manzouma.app.data.applySearchFilter(
        hits,
        com.manzouma.app.data.SearchFilter(
            kinds = kinds,
            sender = fromNora,
            days = periodDays,
            topicId = topicId,
            inTopicOnly = inTopicOnly
        ),
        nowMs
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Darker than before, not opaque: the thread stays faintly there (Ahmed).
            .background(Color.Black.copy(alpha = 0.86f))
            .pointerInput(Unit) { detectTapGestures { onClose() } }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarBand()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                .pointerInput(Unit) { detectTapGestures { } },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                rimGlow = true
            ) {
            SearchFieldRow(field = field, lang = lang, onClose = onClose)
            }

            // The chips: the kind of result, and the topic he is in (بند ٣٩ و٤٠).
            if (query.isNotBlank()) {
                SearchFilterRow(
                    lang = lang,
                    kinds = kinds,
                    onKindsChange = { kinds = it },
                    fromNora = fromNora,
                    onFromNoraChange = { fromNora = it },
                    periodDays = periodDays,
                    onPeriodDaysChange = { periodDays = it },
                    inTopicOnly = inTopicOnly,
                    onInTopicToggle = { inTopicOnly = !inTopicOnly },
                    topicId = topicId
                )
                Text(
                    text = resultCountLabel(shown.size, lang) + if (hasMore) "+" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }

            SearchResultsList(
                shown = shown,
                lang = lang,
                hasMore = hasMore,
                onLoadMore = onLoadMore,
                onPick = onPick
            )
        }
    }
}

/**
 * How many messages the search found, in Arabic's own count: «رسالة واحدة», «رسالتان», and
 * «٣ رسائل» from three up, in the same digits the rest of the app writes.
 */
private fun resultCountLabel(count: Int, lang: AppLanguage): String = when {
    lang != AppLanguage.AR -> if (count == 1) "1 message" else "$count messages"
    count == 0 -> "مفيش رسايل"
    count == 1 -> "رسالة واحدة"
    count == 2 -> "رسالتان"
    count <= 10 -> "${count.toArabicDigits()} رسائل"
    else -> "${count.toArabicDigits()} رسالة"
}


/**
 * The message menu, placed against its bubble inside the thread: under the bubble, or
 * above it when the bubble sits in the lower half of the page, so it never runs under the
 * composer. Two panels, not one table (Ahmed, ١٤ ديسمبر).
 */
/** عنصر في قايمة الرسالة: مرة في العمود ومرة في الشريط الأفقي. */


/** One filter pill: the same glass and the same lit rim when it is on. */
/** The filter pills: what kind of result, who said it, how far back, and the open topic. */
/** The box's first line: what he types, and the press that closes the search. */
/** The messages the search found, one glass card each, and «المزيد» when there is more. */
@Composable
private fun SearchResultsList(
    shown: List<com.manzouma.app.data.ChatSearchHit>,
    lang: AppLanguage,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onPick: (ChatMessage) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .testTag("chat_search_results")
    ) {
        itemsIndexed(shown, key = { _, h -> h.message.id }) { _, hit ->
            val message = hit.message
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .springPressable { onPick(message) }
                    .testTag("chat_search_hit_${message.id}"),
                cornerRadius = 14.dp,
                rimGlow = true
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.text.get(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hit.before.isNotBlank()) {
                        Text(
                            text = hit.before,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.35f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = message.timeLabel.get(lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.5f)
                    )
                    if (hit.after.isNotBlank()) {
                        Text(
                            text = hit.after,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.35f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        }
        if (hasMore) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .springPressable(onClick = onLoadMore)
                        .padding(vertical = 10.dp)
                        .testTag("chat_search_more"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = BiText("المزيد", "More").get(lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF35D6F2)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchFieldRow(
    field: androidx.compose.foundation.text.input.TextFieldState,
    lang: AppLanguage,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Both the hint and the field are centred in the same box, so the hint
        // keeps the field's own line even if the field is ever taller than one line.
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (field.text.isEmpty()) {
                Text(
                    text = BiText("دوّر في الشات", "Search the chat").get(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.45f)
                )
            }
            BasicTextField(
                state = field,
                lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                cursorBrush = SolidColor(Color(0xFF35D6F2)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_search_field")
            )
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .springPressable(onClick = onClose)
                .testTag("chat_search_close"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LocalIcons.Close,
                contentDescription = BiText("قفل", "Close").get(lang),
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SearchFilterRow(
    lang: AppLanguage,
    kinds: Set<String>,
    onKindsChange: (Set<String>) -> Unit,
    fromNora: String?,
    onFromNoraChange: (String?) -> Unit,
    periodDays: Int,
    onPeriodDaysChange: (Int) -> Unit,
    inTopicOnly: Boolean,
    onInTopicToggle: () -> Unit,
    topicId: String?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(androidx.compose.foundation.rememberScrollState())
            .testTag("chat_search_filters"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            "" to BiText("الكل", "All"),
            "image" to BiText("صور", "Photos"),
            "video" to BiText("فيديو", "Video"),
            "file" to BiText("ملفات", "Files"),
            "link" to BiText("لينكات", "Links"),
            "voice" to BiText("صوت", "Voice")
        ).forEach { (key, label) ->
            val on = if (key.isEmpty()) kinds.isEmpty() else key in kinds
            SearchChip(
                label = label.get(lang),
                on = on,
                tag = "chat_search_filter_${key.ifEmpty { "all" }}",
                onClick = {
                    onKindsChange(
                        when {
                            key.isEmpty() -> emptySet()
                            key in kinds -> kinds - key
                            else -> kinds + key
                        }
                    )
                }
            )
        }
        listOf(
            null to BiText("من الكل", "Anyone"),
            "me" to BiText("مني", "From me"),
            "nora" to BiText("من نورا", "From Nora")
        ).forEach { (key, label) ->
            val on = fromNora == key
            SearchChip(
                label = label.get(lang),
                on = on,
                tag = "chat_search_sender_${key ?: "any"}",
                onClick = {
                    onFromNoraChange(key)
                }
            )
        }
        listOf(
            0 to BiText("كل الوقت", "Any time"),
            7 to BiText("٧ أيام", "7 days"),
            30 to BiText("٣٠ يوم", "30 days")
        ).forEach { (days, label) ->
            val on = periodDays == days
            SearchChip(
                label = label.get(lang),
                on = on,
                tag = "chat_search_period_$days",
                onClick = {
                    onPeriodDaysChange(days)
                }
            )
        }
        if (topicId != null) {
            SearchChip(
                label = BiText("الموضوع ده بس", "This topic only").get(lang),
                on = inTopicOnly,
                tag = "chat_search_in_topic",
                onClick = {
                    onInTopicToggle()
                }
            )
        }
    }
}

@Composable
private fun SearchChip(label: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (on) Color(0xFF35D6F2).copy(alpha = 0.22f)
                else Color.White.copy(alpha = 0.06f)
            )
            .border(
                1.dp,
                if (on) Color(0xFF35D6F2).copy(alpha = 0.7f)
                else Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(12.dp)
            )
            .springPressable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (on) Color(0xFF35D6F2) else Color.White.copy(alpha = 0.7f)
        )
    }
}

/** الموجة: بارات بتترسم من المستويات، وبتتسحب لتحديد مكان التشغيل. */
@Composable
internal fun VoiceWave(
    levels: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null
) {
    // من غير تسجيل حقيقي (زي الرندر) بنرسم شكل موجة ثابت بدل خط مسطّح.
    val shown = if (levels.size < 8) {
        List(34) { i -> 0.18f + ((i * 37) % 11) / 16f }
    } else {
        levels.takeLast(60)
    }
    androidx.compose.foundation.Canvas(
        modifier = modifier
            .then(
                if (onSeek != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            onSeek((offset.x / size.width).coerceIn(0f, 1f))
                        }
                    }.pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            onSeek((change.position.x / size.width).coerceIn(0f, 1f))
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // بار لكل خانة، متساوية، بعرض نص الخانة تقريبًا.
        val slot = size.width / shown.size
        val barW = (slot * 0.55f).coerceAtLeast(1.5f)
        val mid = size.height / 2f
        shown.forEachIndexed { i, level ->
            val h = (size.height * level).coerceAtLeast(2.dp.toPx())
            val x = i * slot + (slot - barW) / 2f
            val played = (i.toFloat() / shown.size) <= progress
            drawRoundRect(
                color = if (played) Color(0xFF35D6F2).copy(alpha = 0.95f)
                else Color.White.copy(alpha = 0.45f),
                topLeft = androidx.compose.ui.geometry.Offset(x, mid - h / 2f),
                size = androidx.compose.ui.geometry.Size(barW, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f)
            )
        }
    }
}



/** شريحة أكشن في شريط الأكشنز اللي فوق (نمط تليجرام). */
@Composable
private fun ActionBarChip(
    label: String,
    tag: String,
    color: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .springPressable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1
        )
    }
}

/**
 * The bubble's words, the quote above them, and the file or the photo under them.
 *
 * When he asked for the text itself («تحديد نص», بند ٢٢) the words sit inside a
 * [androidx.compose.foundation.text.selection.SelectionContainer], so the finger can pick a
 * part of the message and copy it like any other text. Otherwise the bubble is drawn exactly
 * as it was.
 */
@Composable
private fun BubbleWords(
    state: BubbleState,
    callbacks: BubbleCallbacks,
    mediaOnly: Boolean,
    quotedThumb: androidx.compose.ui.graphics.ImageBitmap?,
    linkContext: android.content.Context
) {
    if (state.selectingText) {
        androidx.compose.foundation.text.selection.SelectionContainer {
            BubbleContentColumn(
                message = state.message,
                lang = state.lang,
                searchWord = state.searchWord,
                mediaOnly = mediaOnly,
                quoted = state.quoted,
                quotedThumb = quotedThumb,
                onOpenQuoted = callbacks.onOpenQuoted,
                historyFor = state.historyFor,
                onToggleHistory = callbacks.onToggleHistory,
                onOpenMedia = callbacks.onOpenMedia,
                onOpenAlbum = callbacks.onOpenAlbum,
                linkContext = linkContext
            )
        }
    } else {
        BubbleContentColumn(
            message = state.message,
            lang = state.lang,
            searchWord = state.searchWord,
            mediaOnly = mediaOnly,
            quoted = state.quoted,
            quotedThumb = quotedThumb,
            onOpenQuoted = callbacks.onOpenQuoted,
            historyFor = state.historyFor,
            onToggleHistory = callbacks.onToggleHistory,
            onOpenMedia = callbacks.onOpenMedia,
            onOpenAlbum = callbacks.onOpenAlbum,
            linkContext = linkContext
        )
    }
}

@Composable
internal fun MenuInThread(
    message: ChatMessage,
    rect: () -> androidx.compose.ui.geometry.Rect,
    pageHeightPx: Int,
    lang: com.manzouma.app.data.AppLanguage,
    onReact: (String) -> Unit,
    // The commands themselves, built by the caller: the menu draws them, it does not decide.
    entries: List<MenuEntry>
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    // ملزوقة في البالونة: ٦dp بين الفقاعة وكل شريط، مش مسافة تتوه فيها (أحمد، ١٥ ديسمبر).
    val gapPx = with(density) { 6.dp.toPx() }
    var stripHeightPx by remember { mutableIntStateOf(0) }
    var rowHeightPx by remember { mutableIntStateOf(0) }
    // Bubbles sit absolute: Nora left, his right, in both languages — and Alignment is
    // absolute too, so the menu takes the bubble's own side, not the layout direction's.
    val side = if (message.isFromNora) Alignment.TopStart else Alignment.TopEnd

    // تحت البالونة؟ لو مفيش مكان، القايمة تطلع فوقها والشريط يفضل فوق القايمة (أحمد).
    val fitsBelow = {
        val r = rect()
        pageHeightPx <= 0 || r.bottom + gapPx + rowHeightPx <= pageHeightPx - gapPx
    }
    val rowTop = {
        val r = rect()
        (if (fitsBelow()) r.bottom + gapPx else r.top - gapPx - rowHeightPx).coerceAtLeast(0f)
    }
    val stripTop = {
        val r = rect()
        val y = if (fitsBelow()) {
            r.top - gapPx - stripHeightPx
        } else {
            rowTop() - gapPx - stripHeightPx
        }
        y.coerceAtLeast(0f)
    }

    Box(modifier = Modifier.fillMaxSize().zIndex(2f)) {
        // شريط الرياكشن: فوق البالونة، ملزوق فيها.
        MessageMenu(
            message = message,
            lang = lang,
            above = true,
            onReact = onReact,
            entries = entries,
            emojiOnly = true,
            modifier = Modifier
                .align(side)
                .padding(horizontal = 16.dp)
                .onSizeChanged { stripHeightPx = it.height }
                .offset { androidx.compose.ui.unit.IntOffset(0, stripTop().toInt()) }
        )

        // القايمة: تحت البالونة.
        MessageMenu(
            message = message,
            lang = lang,
            above = false,
            onReact = onReact,
            entries = entries,
            actionsOnly = true,
            stripWidthPx = rect().width.toInt(),
            modifier = Modifier
                .align(side)
                .padding(horizontal = 16.dp)
                .onSizeChanged { rowHeightPx = it.height }
                .offset { androidx.compose.ui.unit.IntOffset(0, rowTop().toInt()) }
        )
    }
}

/**
 * The menu itself: the reactions in a strip of their own, the message's commands in a
 * group under it, with a gap between the two.
 */
@Composable
private fun MessageMenu(
    message: ChatMessage,
    lang: com.manzouma.app.data.AppLanguage,
    above: Boolean,
    onReact: (String) -> Unit,
    // The commands, already built: the menu draws them, it does not decide them.
    entries: List<MenuEntry>,
    modifier: Modifier = Modifier,
    // الإيموجي بس، أو الأكشنز بس: الضغطة المطولة بقت تطلع الإيموجي فوق الفقاعة،
    // والقايمة بتطلع في الشريط اللي فوق (أحمد).
    emojiOnly: Boolean = false,
    actionsOnly: Boolean = false,
    // The message's own width in pixels: the commands strip is exactly as wide as the note it
    // belongs to, and never wider.
    stripWidthPx: Int = 0
) {
    val enter = remember {
        androidx.compose.animation.core.Animatable(if (HarnessHooks.renderStatic) 1f else 0f)
    }
    LaunchedEffect(Unit) {
        if (!HarnessHooks.renderStatic) enter.animateTo(1f, Motion.bubbleEnter())
    }
    Column(
        modifier = modifier
            // The commands are a strip of their own: it takes the width its labels need (up
            // to the page's own edge) instead of being squeezed into the reactions' width and
            // clipping the first one. The reactions keep the narrow column.
            .then(
                when {
                    actionsOnly && stripWidthPx > 0 -> Modifier.widthIn(
                        min = 176.dp,
                        max = with(androidx.compose.ui.platform.LocalDensity.current) {
                            stripWidthPx.toDp()
                        }
                    )
                    actionsOnly -> Modifier
                    else -> Modifier.widthIn(min = 176.dp, max = 236.dp)
                }
            )
            .graphicsLayer {
                val p = enter.value
                transformOrigin = TransformOrigin(0.5f, if (above) 1f else 0f)
                val sc = Motion.BUBBLE_ENTER_SCALE + (1f - Motion.BUBBLE_ENTER_SCALE) * p
                scaleX = sc
                scaleY = sc
                alpha = p
            },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
if (!actionsOnly) {
            Row(
                modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B1A24).copy(alpha = 0.97f))
                .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("chat_reaction_strip"),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.manzouma.app.data.QuickReactions.forEach { emoji ->
                Text(
                    text = emoji,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .springPressable { onReact(emoji) }
                        .padding(4.dp)
                )
            }
        }
        }
        // عناصر القايمة، مرة واحدة، وتترسم عمودي أو شريط أفقي حسب المكان.
        if (!emojiOnly) {
            if (actionsOnly) {
                // شريط أفقي تحت البالونة (أحمد، ٧:٥٠ ص). على نفس زجاج كروت الذاكرة
                // والتذكيرات، فالكلام بيقعد على سطحه مش على اللي وراه.
                // A solid body under the same glass: the commands sit on their own surface,
                // so nothing behind them (a file name, a line of a message) reads through the
                // letters. The rim is the cards' rim.
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.98f))
                ) {
                LiquidGlassSurface(
                    modifier = Modifier.testTag("chat_action_group"),
                    cornerRadius = 18.dp,
                    rimGlow = true,
                    sheen = false
                ) {
                    // One row, the note's own width, scrolling if it must: the approved shape.
                    Row(
                        modifier = Modifier
                            .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        entries.forEach { entry ->
                            ActionBarChip(entry.label(lang), entry.tag, entry.color) { entry.run() }
                        }
                    }
                }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.97f))
                        .border(
                            1.dp, Color(0xFF35D6F2).copy(alpha = 0.28f), RoundedCornerShape(18.dp)
                        )
                        .padding(vertical = 6.dp)
                        .testTag("chat_action_group"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    entries.forEach { entry ->
                        MessageAction(entry.ar, entry.en, entry.tag, entry.color, lang) { entry.run() }
                    }
                }
            }
        }
    }
}

/** The words of a message with every web address in them made tappable, one by one. */
internal fun linkifyWords(
    words: String
): androidx.compose.ui.text.AnnotatedString {
    val marked = androidx.compose.ui.text.buildAnnotatedString {
        append(words)
        val pattern = Regex("https?://[^\\s]+")
        pattern.findAll(words).forEach { hit ->
            var text = hit.value
            // A full stop or a bracket after a link belongs to the sentence, not the address.
            while (text.isNotEmpty() && text.last() in ".,;:!?)]}\u00BB\u061F\u060C") {
                text = text.dropLast(1)
            }
            if (text.length <= "https://".length) return@forEach
            addLink(
                androidx.compose.ui.text.LinkAnnotation.Url(
                    url = text,
                    styles = androidx.compose.ui.text.TextLinkStyles(
                        androidx.compose.ui.text.SpanStyle(
                            color = androidx.compose.ui.graphics.Color(0xFF35D6F2),
                            textDecoration =
                                androidx.compose.ui.text.style.TextDecoration.Underline
                        )
                    )
                ),
                hit.range.first,
                hit.range.first + text.length
            )
        }
    }
    return marked
}

/** The line between one day and the next in the thread (Ahmed, بند ٢١). */
@Composable
internal fun ChatDayDivider(label: String, lang: AppLanguage) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("chat_day_${label}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.75f),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.22f))
                .padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}


/**
 * The words of a message as they are drawn: bold, italic and struck-through runs written
 * with markdown in the message itself, the links in them, and the search word lit
 * (Ahmed, بند ٢٥). The markers never reach the bubble: only what they mark.
 */
/** The address's own domain, with no request and no Android parse: just the string. */
internal fun domainOf(url: String): String {
    val withoutScheme = url.removePrefix("https://").removePrefix("http://")
    val host = withoutScheme.substringBefore('/').substringBefore('?')
    return host.removePrefix("www.").ifBlank { withoutScheme }
}

/** One piece of a message: words, a block of code, or a quote (بند ١٩). */
internal sealed class MessageBlock {
    data class Words(val text: String) : MessageBlock()
    data class Code(val text: String) : MessageBlock()
    data class Quote(val text: String) : MessageBlock()
}

/**
 * Splits a message into what it carries: a fenced run stands in its own box, a run of `>`
 * lines is a quote, and everything else stays words.
 */
internal fun messageBlocks(words: String): List<MessageBlock> {
    val out = mutableListOf<MessageBlock>()
    val wordsRun = StringBuilder()
    val codeRun = StringBuilder()
    val quoteRun = StringBuilder()
    var inCode = false
    fun flushWords() {
        if (wordsRun.isNotBlank()) out += MessageBlock.Words(wordsRun.toString().trim('\n'))
        wordsRun.setLength(0)
    }
    fun flushCode() {
        if (codeRun.isNotBlank()) out += MessageBlock.Code(codeRun.toString().trim('\n'))
        codeRun.setLength(0)
    }
    fun flushQuote() {
        if (quoteRun.isNotBlank()) out += MessageBlock.Quote(quoteRun.toString().trim('\n'))
        quoteRun.setLength(0)
    }
    words.split('\n').forEach { line ->
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("```") -> {
                if (inCode) {
                    inCode = false
                    flushCode()
                } else {
                    flushWords()
                    flushQuote()
                    inCode = true
                }
            }
            inCode -> codeRun.append(line).append('\n')
            trimmed.startsWith(">") -> {
                flushWords()
                quoteRun.append(trimmed.removePrefix(">").removePrefix(" ")).append('\n')
            }
            else -> {
                flushQuote()
                wordsRun.append(line).append('\n')
            }
        }
    }
    if (inCode) flushCode() else flushQuote()
    flushWords()
    return if (out.isEmpty()) listOf(MessageBlock.Words(words)) else out
}

internal fun richWords(
    words: String,
    needle: String = ""
): androidx.compose.ui.text.AnnotatedString {
    val visible = StringBuilder()
    val styles = mutableListOf<Triple<Int, Int, androidx.compose.ui.text.SpanStyle>>()
    var i = 0
    while (i < words.length) {
        val marker = richMarkerAt(words, i)
        if (marker != null) {
            val end = words.indexOf(marker, i + marker.length)
            if (end > i + marker.length) {
                val start = visible.length
                visible.append(words, i + marker.length, end)
                val style = richStyleFor(marker)
                styles += Triple(start, visible.length, style)
                i = end + marker.length
                continue
            }
        }
        visible.append(words[i])
        i++
    }
    val text = visible.toString()
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        styles.forEach { (start, end, style) -> addStyle(style, start, end) }
        // Links stay links, inside or outside a formatted run.
        Regex("https?://[^\\s]+").findAll(text).forEach { hit ->
            var link = hit.value
            while (link.isNotEmpty() && link.last() in ".,;:!?)]}\u00BB\u061F\u060C") {
                link = link.dropLast(1)
            }
            if (link.length > "https://".length) {
                addLink(
                    androidx.compose.ui.text.LinkAnnotation.Url(
                        url = link,
                        styles = androidx.compose.ui.text.TextLinkStyles(
                            androidx.compose.ui.text.SpanStyle(
                                color = androidx.compose.ui.graphics.Color(0xFF35D6F2),
                                textDecoration =
                                    androidx.compose.ui.text.style.TextDecoration.Underline
                            )
                        )
                    ),
                    hit.range.first,
                    hit.range.first + link.length
                )
            }
        }
        val term = needle.trim()
        if (term.isNotEmpty()) {
            var at = text.indexOf(term, ignoreCase = true)
            while (at >= 0) {
                addStyle(
                    androidx.compose.ui.text.SpanStyle(
                        background = androidx.compose.ui.graphics.Color(0x5535D6F2),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    ),
                    at,
                    at + term.length
                )
                at = text.indexOf(term, at + term.length, ignoreCase = true)
            }
        }
    }
}

/**
 * An album in one bubble: up to ten pictures and videos in a grid, one caption under them,
 * and a tap opens the whole set as a slider (Ahmed, بند ٣٣).
 */

/** The formatting marker that starts at this position, if one does. */
private fun richMarkerAt(words: String, i: Int): String? = when {
    words.startsWith("**", i) -> "**"
    words.startsWith("~~", i) -> "~~"
    words[i] == '*' -> "*"
    words[i] == '_' -> "_"
    // `code`: a run in the fixed-width face on its own tint (بند ٦٠).
    words[i] == '`' -> "`"
    else -> null
}

/** What each marker draws. */
private fun richStyleFor(marker: String): androidx.compose.ui.text.SpanStyle = when (marker) {
    "**" -> androidx.compose.ui.text.SpanStyle(
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
    )
    "~~" -> androidx.compose.ui.text.SpanStyle(
        textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
    )
    "`" -> androidx.compose.ui.text.SpanStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
        background = androidx.compose.ui.graphics.Color(0x22FFFFFF)
    )
    else -> androidx.compose.ui.text.SpanStyle(
        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
    )
}

@Composable
private fun AlbumGrid(
    items: List<ChatAttachment>,
    lang: AppLanguage,
    onOpen: (Int) -> Unit
) {
    val rows = (items.size + 2) / 3
    Column(
        modifier = Modifier
            .width(232.dp)
            .testTag("chat_album"),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        var index = 0
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(3) {
                    if (index < items.size) {
                        val at = index
                        val att = items[at]
                        val frame = if (att.kind == ChatAttachmentKind.VIDEO) {
                            rememberVideoFrame(att.path)
                        } else {
                            rememberChatImage(att.path)
                        }
                        Box(
                            modifier = Modifier
                                .size(75.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0C2230).copy(alpha = 0.55f))
                                .springPressable { onOpen(at) }
                                .testTag("chat_album_item_$at"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (frame != null) {
                                Image(
                                    bitmap = frame,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (att.kind == ChatAttachmentKind.VIDEO) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = BiText("فيديو", "Video").get(lang),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(75.dp))
                    }
                    index++
                }
            }
        }
    }
}

/** The longest message the composer takes, the way the big chats do it (بند ٥٧). */
internal const val MAX_MESSAGE_LENGTH = 4096

/** How long a video runs, read once per file (بند ٦٧). 0 when it cannot be read. */
private fun videoLengthMs(path: String): Long = runCatching {
    val retriever = android.media.MediaMetadataRetriever()
    try {
        retriever.setDataSource(path)
        retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
    } finally {
        runCatching { retriever.release() }
        .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:videoLengthMs failed", it) }
    }
}.getOrDefault(0L)

/**
 * The time under the bubble and the topic count beside it: the bubble's own tail,
 * drawn outside the bubble against its edge. Reads only what it is given.
 */
@Composable
internal fun BubbleTimeRow(
    message: ChatMessage,
    lang: AppLanguage,
    now: () -> Long,
    topicReplies: Int,
    hasOpenTopic: Boolean,
    // النجمة: الرسالة في المفضلة، فبتتحط جنب وقتها.
    starred: Boolean = false,
    failedCloud: Boolean = false,
    // Why it did not go through, shown as a fact beside the retry (his decision, 30 Dec).
    failedReason: String? = null,
    sendingLabel: String? = null,
    sending: Boolean = false,
    onRetryCloud: () -> Unit = {},
    // A message that truly cannot go is removable from here, in one tap: it used to be
    // deletable only from the long-press menu, so a send that failed sat in the thread with a
    // red line under it and no way out that he could see (30 Dec).
    onClear: () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 3.dp)
            // A margin from the screen's own edge, the same on both sides: the label sat
            // flush against it on his side and read as cut, while the picture's own time
            // on the other side had room (review, ١٥ ديسمبر).
            .padding(horizontal = TIME_LABEL_MARGIN)
    ) {
        if (sending && !failedCloud) {
            // في السكة: نفس مكان كلمة «إعادة» ونفس الحجم، بلون هادي، وبتشيل نفسها أول ما
            // السحابة تاخد الرسالة أو ترفضها (أحمد، ١٨ ديسمبر).
            Text(
                text = sendingLabel ?: BiText("بيتبعت…", "Sending…").get(lang),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("chat_sending_${message.id}")
            )
        }
        if (failedCloud) {
            // ما وصلتش للسحابة: كلمة صغيرة جنب الوقت، ودوسة عليها تعيد المحاولة.
            Text(
                text = (failedReason?.let { "ما وصلتش — $it · " } ?: "ما وصلتش · ") +
                    BiText("إعادة المحاولة", "Retry").get(lang),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFF8A80),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onRetryCloud)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("chat_retry_${message.id}")
            )
            Text(
                text = BiText("امسح", "Clear").get(lang),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier
                    .padding(start = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClear)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("chat_clear_${message.id}")
            )
        }
        if (starred) {
            Text(
                text = "★",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFFD166),
                modifier = Modifier
                    .padding(end = 3.dp)
                    .testTag("chat_starred_${message.id}")
            )
        }
        Text(
            text = if (message.sentAt > 0L) {
                com.manzouma.app.data.chatTimeLabel(message.sentAt, lang, now())
            } else {
                message.timeLabel.get(lang)
            },
            style = MaterialTheme.typography.labelSmall.copy(
                lineHeight = 12.sp,
                // A 12sp line box is shorter than the font's own, and without this the
                // glyphs were trimmed: «٤:١٣ م» lost part of its last letter on the
                // device (review, ١٥ ديسمبر).
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.None
                )
            ),
            color = Color.White.copy(alpha = 0.55f),
            // Its own node, so a test can measure where the label lands on the page.
            modifier = Modifier.testTag("chat_time_${message.id}")
        )
        if (hasOpenTopic && topicReplies > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = BiText("موضوع", "Topic").get(lang) + " · " + topicReplies,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 12.sp),
                // رمادي هادي: عدّاد الموضوع مش رياكشن، ومياخدش لون
                // الرياكشن السماوي (اتخلبط عليه فعلاً).
                color = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.testTag("chat_topic_count_${message.id}")
            )
        }
    }
}

/**
 * The reaction badge on the bubble's own outer edge: the side its tail hangs from, in
 * both languages. Reads only what it is given; nothing here changes state.
 */
@Composable
private fun BoxScope.BubbleReactionBadge(
    reaction: String,
    onRight: Boolean,
    rtl: Boolean,
    messageId: String
) {
                Box(
                    modifier = Modifier
                        .align(
                            if (onRight == rtl) Alignment.BottomStart else Alignment.BottomEnd
                        )
                        // تليجرام: الحبة بتتراكب على الحرف السفلي للفقاعة، نصّها تحت
                        // الحرف ونصّها عليه، مش جوه سطر الوقت.
                        .offset(x = if (onRight) 8.dp else (-8).dp, y = REACTION_BADGE_DROP)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF12303C).copy(alpha = 0.98f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                        .padding(start = 6.dp, end = 7.dp, top = 2.dp, bottom = 3.dp)
                        .testTag("chat_reaction_badge_${messageId}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = reaction, fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "1",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
}

/**
 * «اتعدلت» and the earlier text behind it: the marker and the history strip inside the
 * bubble. Reads only what it is given; the tap goes back up through `onToggleHistory`.
 */
@Composable
internal fun ColumnScope.BubbleEditHistory(
    edited: Boolean,
    editHistory: List<String>,
    messageId: String,
    lang: AppLanguage,
    showHistory: Boolean,
    onToggleHistory: (String) -> Unit
) {
                    if (edited) {
                        // «اتعدلت», and a tap shows what it said before (Ahmed).
                        Text(
                            text = BiText("اتعدلت", "edited").get(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier
                                .align(Alignment.End)
                                .springPressable { onToggleHistory(messageId) }
                                .testTag("chat_edited_${messageId}")
                        )
                    }
                    if (showHistory && editHistory.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.25f))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("chat_edit_history_${messageId}")
                        ) {
                            editHistory.forEach { old ->
                                Text(
                                    text = old,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
}

/**
 * The message this one answers, quoted inside it: who said it, one line of what they said,
 * and the picture itself when there is one to show. The thumbnail is measured above, in
 * `ChatBubble`, so the bubble keeps its state and this only draws.
 */
@Composable
internal fun BubbleQuotedStrip(
    q: ChatMessage,
    thumb: ImageBitmap?,
    mediaOnly: Boolean,
    messageId: String,
    lang: AppLanguage,
    onOpenQuoted: (ChatMessage) -> Unit
) {
    val deleted = q.deletedForAll || q.deletedForMe
    val who = if (q.isFromNora) {
        BiText("نورا", "Nora").get(lang)
    } else {
        BiText("أنت", "You").get(lang)
    }
    Row(
        modifier = Modifier
            .padding(bottom = if (mediaOnly) 6.dp else 4.dp)
            // تليجرام: بلوك غامق بسيط، مش زجاج.
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.22f))
            .springPressable(enabled = !deleted) { onOpenQuoted(q) }
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .heightIn(min = 40.dp)
            .testTag("bubble_quote_${messageId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .background(Color(0xFF35D6F2).copy(alpha = 0.9f))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                // «أنت · رد على رسالة»: the chain stays readable one
                // step back (بند ٦٣).
                text = if (q.replyToId != null && !deleted) {
                    who + " · " + BiText("رد على رسالة", "a reply").get(lang)
                } else {
                    who
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF35D6F2).copy(alpha = 0.95f),
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = if (deleted) {
                    BiText("رسالة محذوفة", "Deleted message").get(lang)
                } else {
                    quoteLine(q, lang)
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (thumb != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Image(
                bitmap = thumb,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
        }
    }
}

/**
 * What the message carries: the photo, the frame of a video, the file, or the album grid.
 * «حذف للجميع» is gone, so a message deleted for him simply carries nothing.
 */
@Composable
internal fun BubbleAttachments(
    message: ChatMessage,
    lang: AppLanguage,
    onOpenMedia: (ChatAttachment) -> Unit,
    onOpenAlbum: (List<ChatAttachment>, Int) -> Unit
) {
    val carried = message.allAttachments()
    if (carried.size > 1) {
        AlbumGrid(
            items = carried,
            lang = lang,
            onOpen = { index -> onOpenAlbum(carried, index) }
        )
    } else {
        carried.firstOrNull()?.let { att ->
            ChatAttachmentView(att, lang, onOpen = { onOpenMedia(att) })
        }
    }
}

/**
 * The reply arrow the swipe uncovers, on the bubble's leading edge. It is drawn from the
 * bubble's own scope: that scope may draw past the bubble's bounds (the halo already does),
 * and the bubble's glass is translucent, so an arrow placed under it would ghost through
 * the words instead of being uncovered.
 *
 * The progress is read inside the draw phase, so a drag never recomposes the bubble.
 */
private fun Modifier.drawSwipeArrow(progress: () -> Float): Modifier = this.drawWithContent {
    drawContent()
    val p = progress()
    if (p > 0f) {
        val tint = Color(0xFF35D6F2).copy(alpha = 0.95f * p)
        val aw = 20.dp.toPx()
        val ah = 20.dp.toPx()
        val left = -34.dp.toPx()
        val cy = size.height / 2f
        val stroke = 2.2.dp.toPx()
        drawLine(
            tint,
            androidx.compose.ui.geometry.Offset(left + aw * 0.12f, cy),
            androidx.compose.ui.geometry.Offset(left + aw * 0.88f, cy),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            tint,
            androidx.compose.ui.geometry.Offset(left + aw * 0.12f, cy),
            androidx.compose.ui.geometry.Offset(left + aw * 0.44f, cy - ah * 0.26f),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            tint,
            androidx.compose.ui.geometry.Offset(left + aw * 0.12f, cy),
            androidx.compose.ui.geometry.Offset(left + aw * 0.44f, cy + ah * 0.26f),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}
