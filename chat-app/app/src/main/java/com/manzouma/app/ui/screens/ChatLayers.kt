package com.manzouma.app.ui.screens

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

/**
 * Where a popup sits, in physical screen sides rather than start/end.
 *
 * His four observations (30 Dec): the grid at the top right opened its sheet on the left, the
 * three dots at the top left opened theirs on the right, and the "+" at the bottom left opened
 * its sheet on the right. Every one was mirrored, because the popup layer is laid out
 * left-to-right while the page around it is right-to-left, so `Start` and `End` resolve to the
 * opposite side of the button that opened them.
 *
 * A bias alignment is absolute: -1 is the left edge and 1 the right, whatever the layout
 * direction. Each popup is pinned to the same edge as its own button, so no menu can drift
 * again - and a new menu picks a constant instead of an assumption.
 */
internal object PopupAnchor {

    /**
     * The alignment for a popup on a given physical side. Compose mirrors a bias alignment in
     * a right-to-left layout, so the horizontal bias is flipped here rather than trusted: the
     * side asked for is the side that comes out, whatever the page's direction is.
     */
    @androidx.compose.runtime.Composable
    fun on(right: Boolean, bottom: Boolean): androidx.compose.ui.Alignment {
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
            androidx.compose.ui.unit.LayoutDirection.Rtl
        val horizontal = if (right == rtl) -1f else 1f
        val vertical = if (bottom) 1f else -1f
        return androidx.compose.ui.BiasAlignment(horizontal, vertical)
    }
}

/** The header's own menu: the four things the chat page can do to itself. */
@Composable
internal fun ChatHeaderMenu(
    lang: AppLanguage,
    topPadding: androidx.compose.ui.unit.Dp,
    onPickBackground: () -> Unit,
    onSearch: () -> Unit,
    onClearChat: () -> Unit,
    onTopics: () -> Unit,
    onToggleDeep: () -> Unit,
    deepOn: Boolean,
    deepRemaining: Int?,
    onSettings: () -> Unit,
    onDismiss: () -> Unit
) {
            ChatGlassMenu(
                alignment = PopupAnchor.on(right = false, bottom = false),
                topPadding = topPadding,
                onDismiss = onDismiss
            ) {
                // خلفية الشات فضلت هنا: ليها صورتين مختلفين، خلفية البرنامج في
                // الإعدادات وخلفية الشات في مكانها (أحمد، ١٧ ديسمبر).
                AttachMenuItem(
                    label = BiText("تغيير خلفية الشات", "Change the chat background").get(lang),
                    tag = "chat_menu_background",
                    onPick = onPickBackground
                )
                AttachMenuItem(
                    label = BiText("سيرش في الشات", "Search the chat").get(lang),
                    tag = "chat_menu_search",
                    onPick = onSearch
                )
                AttachMenuItem(
                    label = BiText("مسح الشات", "Clear chat").get(lang),
                    tag = "chat_menu_clear",
                    onPick = onClearChat
                )
                // «فتح كمواضيع» بدل «تصدير الشات» (أحمد).
                AttachMenuItem(
                    label = BiText("فتح كمواضيع", "Open as topics").get(lang),
                    tag = "chat_menu_topics",
                    onPick = onTopics
                )
                // «تفكير عميق» مفتاح لا زر: الضغطة تقلبه، والحالة تفضل لحد ما يطفّيها
                // بنفسه. العدّاد اللي جنبه هو اللي فضل من حصة النهارده.
                AttachMenuItem(
                    label = deepLabel(lang, deepOn, deepRemaining),
                    tag = "chat_menu_deep",
                    onPick = onToggleDeep,
                    accent = deepOn
                )
                AttachMenuItem(
                    label = BiText("الإعدادات", "Settings").get(lang),
                    tag = "chat_menu_settings",
                    onPick = onSettings
                )
                // القفل والكتم ومنع اللقط بقوا في إعدادات الرئيسية: مكان واحد لكل قرار.
            }
}

/** The places this app has besides the chat: every one of them is a page, not an action. */
@Composable
internal fun ChatPagesMenu(
    lang: AppLanguage,
    topPadding: androidx.compose.ui.unit.Dp,
    onConnections: () -> Unit,
    onReminders: () -> Unit,
    onMemory: () -> Unit,
    onDismiss: () -> Unit
) {
    ChatGlassMenu(
        // The grid button is at the top right: the sheet opens on that same edge.
        alignment = PopupAnchor.on(right = true, bottom = false),
        topPadding = topPadding,
        onDismiss = onDismiss
    ) {
        AttachMenuItem(
            label = BiText("الاتصالات", "Connections").get(lang),
            tag = "pages_connections",
            onPick = onConnections
        )
        AttachMenuItem(
            label = BiText("التذكيرات", "Reminders").get(lang),
            tag = "pages_reminders",
            onPick = onReminders
        )
        AttachMenuItem(
            label = BiText("الذاكرة", "Memory").get(lang),
            tag = "pages_memory",
            onPick = onMemory
        )
    }
}

/** «تفكير عميق · مفعّل · باقي ١٩»: الحالة والعدّاد في سطر واحد. */
private fun deepLabel(lang: AppLanguage, on: Boolean, left: Int?): String {
    val name = BiText("تفكير عميق", "Deep thinking").get(lang)
    val state = if (on) BiText("مفعّل", "On").get(lang) else BiText("مطفّي", "Off").get(lang)
    val count = left?.let { " · " + BiText("باقي", "left").get(lang) + " " + it.toArabicDigits() }
    return "$name · $state" + count.orEmpty()
}

private fun Int.toArabicDigits(): String {
    val digits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return toString().map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}

/**
 * The search layer: the hits the page finds in its own thread, the store's own search a
 * third of a second after the last letter, and the overlay that lists them.
 */
@Composable
internal fun ChatSearchLayer(
    uiState: ChatSlice,
    lang: AppLanguage,
    query: String,
    topicId: String?,
    onQueryChange: (String) -> Unit,
    onSearchChat: (String) -> Unit,
    onLoadMore: () -> Unit,
    onClose: () -> Unit,
    onPick: (ChatMessage) -> Unit
) {
            // The hits the page can find by itself, from the messages it already holds.
            // The model's search is the one that reaches past them into the store, but a
            // page handed a list and nothing else still answers: the results must never
            // be empty just because nobody wired the callback (found by a red test, ١٤
            // ديسمبر).
            // Read off the page's own thread: a search over a long thread used to walk
            // every message on the frame the letter was typed on, so typing stuttered
            // (Ahmed, بند ١٠). The answer arrives when it is ready, and the page keeps
            // drawing meanwhile.
            val localHits by androidx.compose.runtime.produceState(
                initialValue = emptyList<com.manzouma.app.data.ChatSearchHit>(),
                query,
                uiState.chatMessages
            ) {
                val needle = query.trim()
                if (needle.isEmpty()) {
                    value = emptyList()
                    return@produceState
                }
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    val all = uiState.chatMessages
                    all.mapIndexedNotNull { i, m ->
                        val ar = m.text.get(AppLanguage.AR)
                        val en = m.text.get(AppLanguage.EN)
                        if (!ar.contains(needle, ignoreCase = true) &&
                            !en.contains(needle, ignoreCase = true)
                        ) {
                            null
                        } else {
                            com.manzouma.app.data.ChatSearchHit(
                                message = m,
                                before = all.getOrNull(i - 1)?.text?.get(lang).orEmpty(),
                                after = all.getOrNull(i + 1)?.text?.get(lang).orEmpty()
                            )
                        }
                    }.reversed()
                }
            }
            val hits = if (uiState.searchHits.isNotEmpty()) uiState.searchHits else localHits
            LaunchedEffect(query) {
                if (query.isBlank()) return@LaunchedEffect
                // Three hundred milliseconds after the last letter, then the store is
                // asked once (Ahmed, بند ١٠).
                kotlinx.coroutines.delay(300)
                onSearchChat(query)
            }
            ChatSearchOverlay(
                uiState = uiState,
                query = query,
                // «ابحث في الموضوع ده بس» is offered only while a topic is open (بند ٤٠).
                topicId = topicId,
                hits = hits,
                hasMore = uiState.searchHasMore,
                onLoadMore = onLoadMore,
                onQueryChange = onQueryChange,
                onClose = onClose,
                onPick = onPick
            )
}

/** The composer's own menu: a photo, a video, or a file. */
@Composable
internal fun ChatAttachMenu(
    lang: AppLanguage,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickFile: () -> Unit,
    onOpenVault: () -> Unit,
    onDismiss: () -> Unit
) {
            ChatGlassMenu(
                // The "+" is at the bottom left: the sheet opens on that same edge.
                alignment = PopupAnchor.on(right = false, bottom = true),
                bottomPadding = bottomPadding,
                dropDown = false,
                onDismiss = onDismiss
            ) {
                AttachMenuItem(
                    label = BiText("صورة", "Photo").get(lang),
                    tag = "attach_photo",
                    onPick = onPickPhoto
                )
                AttachMenuItem(
                    label = BiText("فيديو", "Video").get(lang),
                    tag = "attach_video",
                    onPick = onPickVideo
                )
                // «ملف»: أي ملف من الجهاز (أحمد: صورة وفيديو وملف بس — مفيش كاميرا
                // ولا موقع ولا جهة اتصال ولا استطلاع).
                AttachMenuItem(
                    label = BiText("ملف", "File").get(lang),
                    tag = "attach_file",
                    onPick = onPickFile
                )
                // The vault opens over the chat, never as a screen of its own.
                AttachMenuItem(
                    label = BiText("الخزنة", "Vault").get(lang),
                    tag = "attach_vault",
                    onPick = onOpenVault
                )
            }
}

/** The chat's own library, over the thread: its pictures, videos, voices, files and links. */
@Composable
internal fun ChatMediaLayer(
    uiState: ChatSlice,
    store: com.manzouma.app.data.ChatMediaStore,
    onDelete: (List<com.manzouma.app.data.MediaItem>) -> Unit,
    onSend: (com.manzouma.app.data.MediaItem) -> Unit,
    onOpenMessage: (com.manzouma.app.data.MediaItem) -> Unit,
    onClose: () -> Unit
) {
            MediaScreen(
                uiState = uiState,
                store = store,
                onClose = onClose,
                onDelete = onDelete,
                onSend = onSend,
                onOpenMessage = onOpenMessage
            )
}

/** A video in the viewer: it plays here, and the picture's own zoom never applies to it. */
@Composable
private fun ViewerVideo(att: ChatAttachment) {
                    // A video plays in the viewer itself, not in a player of its own
                    // (Ahmed, ١٤ ديسمبر).
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx ->
                            android.widget.VideoView(ctx).apply {
                                setVideoPath(att.path)
                                setOnPreparedListener { it.isLooping = false; start() }
                                setMediaController(android.widget.MediaController(ctx).also { mc ->
                                    mc.setAnchorView(this)
                                })
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .testTag("chat_video_player")
                    )
}

/** The album's own strip: two arrows and a count, over the picture. */
@Composable
private fun AlbumSlider(
    album: Pair<List<ChatAttachment>, Int>,
    onShowIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
                    Row(
                        modifier = modifier
                            .padding(bottom = 28.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("chat_album_slider"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "‹",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier
                                .springPressable {
                                    val at = (album.second - 1 + album.first.size) % album.first.size
                                    onShowIndex(at)
                                }
                                .padding(horizontal = 8.dp)
                                .testTag("chat_album_prev")
                        )
                        Text(
                            text = "${album.second + 1} / ${album.first.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Text(
                            text = "›",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier
                                .springPressable {
                                    val at = (album.second + 1) % album.first.size
                                    onShowIndex(at)
                                }
                                .padding(horizontal = 8.dp)
                                .testTag("chat_album_next")
                        )
                    }
}

/** A photo or a video, full screen over the thread: zoom, pan, the album's arrows, the X. */
@Composable
internal fun ChatPhotoViewer(
    att: ChatAttachment,
    album: Pair<List<ChatAttachment>, Int>?,
    lang: AppLanguage,
    onShowIndex: (Int) -> Unit,
    onClose: () -> Unit
) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Solid, not a scrim: nothing of the chat behind shows through the
                    // opened picture (Ahmed).
                    .background(Color.Black)
                    // A tap does nothing here: the page closes with its X, and the picture
                    // zooms and moves under the fingers (Ahmed, ١٤ ديسمبر).
                    .testTag("chat_photo_viewer"),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = rememberChatImage(att.path)
                // Zoom and pan inside the picture; the page is closed by its X, not by a
                // second tap (Ahmed, ١٤ ديسمبر).
                var scale by remember { mutableFloatStateOf(1f) }
                var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                // الشكل الجديد بياخد نقطة الوسط الأول: (centroid, zoom, pan, rotation).
                val zoomState = androidx.compose.foundation.gestures.rememberTransformableState {
                        _, zoomChange, panChange, _ ->
                    scale = (scale * zoomChange).coerceIn(1f, 5f)
                    offset = if (scale > 1.01f) {
                        offset + panChange
                    } else {
                        androidx.compose.ui.geometry.Offset.Zero
                    }
                }
                if (att.kind == ChatAttachmentKind.VIDEO) {
                    ViewerVideo(att = att)
                } else if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = att.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                            .transformable(zoomState)
                            .testTag("chat_photo_image")
                    )
                } else if (imageUnreadable(att.path)) {
                    Text(
                        text = BiText("الصورة مش موجودة على الجهاز", "The photo is not on the device")
                            .get(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                // An album is a slider: the arrows step through it, and the count says
                // where he is (بند ٣٣).
                if (album != null && album.first.size > 1) {
                    AlbumSlider(
                        album = album,
                        onShowIndex = onShowIndex,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarBand()
                        .padding(16.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .springPressable { onClose() }
                        .testTag("chat_photo_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LocalIcons.Close,
                        contentDescription = BiText("اقفل الصورة", "Close the photo").get(lang),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                // «حفظ»: the picture or the video goes into the phone's own gallery, in a
                // folder named after the app, and the page says whether it landed.
                var savedOk by remember(att.path) { mutableStateOf<Boolean?>(null) }
                val saverContext = androidx.compose.ui.platform.LocalContext.current
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarBand()
                        .padding(top = 64.dp, end = 16.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .springPressable {
                                savedOk = com.manzouma.app.data.GallerySaver.save(
                                    context = saverContext,
                                    path = att.path,
                                    isVideo = att.kind == ChatAttachmentKind.VIDEO,
                                    displayName = att.displayName
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("chat_photo_save"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = BiText("حفظ", "Save").get(lang),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                    savedOk?.let { ok ->
                        Text(
                            text = (
                                if (ok) BiText("اتحفظت في الجاليري", "Saved to your gallery")
                                else BiText("مقدرتش أحفظ", "Could not save")
                                ).get(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ok) Color(0xFF8BE28B) else Color(0xFFFFB4A9),
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .testTag("chat_photo_save_result")
                        )
                    }
                }
            }
}

/** The pinned message, in a strip over the thread, with the count and «فك». */
@Composable
internal fun ChatPinStrip(
    message: ChatMessage,
    pinCount: Int,
    lang: AppLanguage,
    onUnpin: () -> Unit
) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B1A24).copy(alpha = 0.94f))
                        .border(1.dp, Color(0xFF35D6F2).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("chat_pin_strip"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📌",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF35D6F2)
                    )
                    Text(
                        text = if (message.deletedForAll) {
                            BiText("رسالة محذوفة", "Deleted message").get(lang)
                        } else {
                            message.text.get(lang)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                    if (pinCount > 1) {
                        Text(
                            text = "${pinCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF35D6F2),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    Text(
                        text = BiText("فك", "Unpin").get(lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF87171),
                        modifier = Modifier
                            .springPressable { onUnpin() }
                            .testTag("chat_pin_unpin")
                    )
                }
}

/** The page's own windows and the small things it shows over the thread. */
internal class ChatOverlayFlags(
    val mediaOpen: MutableState<Boolean>,
    val headerMenuOpen: MutableState<Boolean>,
    val pagesMenuOpen: MutableState<Boolean>,
    val attachMenuOpen: MutableState<Boolean>,
    val vaultOpen: MutableState<Boolean>,
    val confirmClearChat: MutableState<Boolean>,
    val searchOpen: MutableState<Boolean>,
    val topicsOpen: MutableState<Boolean>,
    val memoryOpen: MutableState<Boolean>,
    val remindersOpen: MutableState<Boolean>,
    val connectionsOpen: MutableState<Boolean>,
    val securityOpen: MutableState<Boolean>,
    val settingsOpen: MutableState<Boolean>,
    val banner: MutableState<String?>,
    val pins: MutableState<List<String>>,
    val searchQuery: MutableState<String>,
    val highlightId: MutableState<String?>
)

/** Held once per page, so the page's body is the picture and not its flags. */
@Composable
internal fun rememberChatOverlayFlags(): ChatOverlayFlags {
    val context = androidx.compose.ui.platform.LocalContext.current
    val flags = ChatOverlayFlags(
        mediaOpen = remember { mutableStateOf(HarnessHooks.renderMediaOpen) },
        headerMenuOpen = remember { mutableStateOf(HarnessHooks.renderHeaderMenu) },
        pagesMenuOpen = remember { mutableStateOf(HarnessHooks.renderPagesMenu) },
        attachMenuOpen = remember { mutableStateOf(HarnessHooks.renderAttachMenu) },
        vaultOpen = remember { mutableStateOf(false) },
        confirmClearChat = remember { mutableStateOf(HarnessHooks.renderClearConfirm) },
        searchOpen = remember { mutableStateOf(HarnessHooks.renderSearchOpen) },
        topicsOpen = remember { mutableStateOf(HarnessHooks.renderTopicsOpen) },
        memoryOpen = remember { mutableStateOf(HarnessHooks.renderMemoryOpen) },
        remindersOpen = remember { mutableStateOf(HarnessHooks.renderRemindersOpen) },
        connectionsOpen = remember { mutableStateOf(HarnessHooks.renderConnectionsOpen) },
        securityOpen = remember { mutableStateOf(HarnessHooks.renderSecurityOpen) },
        settingsOpen = remember { mutableStateOf(HarnessHooks.renderSettingsOpen) },
        banner = remember { mutableStateOf<String?>(null) },
        pins = remember { mutableStateOf<List<String>>(emptyList()) },
        searchQuery = remember { mutableStateOf(HarnessHooks.renderSearchQuery) },
        highlightId = remember { mutableStateOf<String?>(null) }
    )
    // A banner says its piece and goes: three seconds, then nothing.
    LaunchedEffect(flags.banner.value) {
        if (flags.banner.value != null) {
            kotlinx.coroutines.delay(3000)
            flags.banner.value = null
        }
    }
    // The pinned messages are read once the page has a context to read them with.
    LaunchedEffect(Unit) {
        flags.pins.value = com.manzouma.app.data.PinnedMessages.load(context)
    }
    return flags
}

/** What the page is doing right now: a reply, a viewer, a selection, a jump. */
internal class ChatInteractions {
    lateinit var undoMessage: MutableState<ChatMessage?>
    lateinit var replyTo: MutableState<ChatMessage?>
    lateinit var stagedAttachment: MutableState<ChatAttachment?>
    lateinit var editingId: MutableState<String?>
    lateinit var historyFor: MutableState<String?>
    lateinit var selectedIds: MutableState<Set<String>>
    lateinit var pendingJump: MutableState<String?>
    lateinit var viewerAlbum: MutableState<Pair<List<ChatAttachment>, Int>?>
    lateinit var openTopicId: MutableState<String?>
    lateinit var selectTextId: MutableState<String?>
    lateinit var detailsFor: MutableState<ChatMessage?>
    lateinit var starred: MutableState<Set<String>>
    lateinit var repliesFor: MutableState<ChatMessage?>
    lateinit var dismissPickers: MutableState<Int>
    // ملف كبير مستني تأكيد قبل ما يتفتح.
    lateinit var pendingOpen: MutableState<ChatAttachment?>
}

/** Held once per page: the thread's own doings, apart from its shape. */
@Composable
internal fun rememberChatInteractions(): ChatInteractions {
    val context = androidx.compose.ui.platform.LocalContext.current
    val interactions = ChatInteractions().apply {
        undoMessage = remember { mutableStateOf<ChatMessage?>(null) }
        replyTo = remember { mutableStateOf<ChatMessage?>(null) }
        stagedAttachment = remember { mutableStateOf<ChatAttachment?>(null) }
        editingId = remember { mutableStateOf<String?>(null) }
        historyFor = remember { mutableStateOf<String?>(null) }
        selectedIds = remember { mutableStateOf<Set<String>>(emptySet()) }
        pendingJump = remember { mutableStateOf<String?>(null) }
        viewerAlbum = remember {
            mutableStateOf<Pair<List<ChatAttachment>, Int>?>(
                HarnessHooks.renderPhotoViewerPath?.let {
                    listOf(ChatAttachment(ChatAttachmentKind.IMAGE, it, "photo.png")) to 0
                }
            )
        }
        openTopicId = remember { mutableStateOf(HarnessHooks.renderOpenTopicId) }
        selectTextId = remember { mutableStateOf<String?>(null) }
        detailsFor = remember { mutableStateOf<ChatMessage?>(null) }
        starred = remember { mutableStateOf(com.manzouma.app.data.StarStore.load(context)) }
        repliesFor = remember { mutableStateOf<ChatMessage?>(null) }
        dismissPickers = remember { mutableIntStateOf(0) }
        pendingOpen = remember { mutableStateOf<ChatAttachment?>(null) }
    }
    // The undo bar says its piece and goes: five seconds, then nothing.
    LaunchedEffect(interactions.undoMessage.value) {
        if (interactions.undoMessage.value != null) {
            kotlinx.coroutines.delay(5000)
            interactions.undoMessage.value = null
        }
    }
    return interactions
}

/** The voice note being recorded, or waiting, or playing back. */
internal class ChatVoiceState(
    val voiceFailed: MutableState<Boolean>,
    val recording: MutableState<Boolean>,
    val recordSeconds: androidx.compose.runtime.MutableIntState,
    val pendingVoice: MutableState<java.io.File?>,
    val pendingVoiceMs: MutableState<Int>,
    val voiceLevels: androidx.compose.runtime.snapshots.SnapshotStateList<Float>,
    val voicePlaying: MutableState<Boolean>,
    val voicePosMs: androidx.compose.runtime.MutableIntState,
    val voiceDurationMs: androidx.compose.runtime.MutableIntState,
    val voicePlayer: MutableState<android.media.MediaPlayer?>
)

/** Held once per page: the recorder's own state, out of the page's body. */
@Composable
internal fun rememberChatVoice(): ChatVoiceState = ChatVoiceState(
    voiceFailed = remember { mutableStateOf(false) },
    recording = remember { mutableStateOf(HarnessHooks.renderRecording) },
    recordSeconds = remember { mutableIntStateOf(0) },
    pendingVoice = remember {
        mutableStateOf(
            if (HarnessHooks.renderVoicePending) java.io.File("/tmp/render.m4a") else null
        )
    },
    pendingVoiceMs = remember { mutableIntStateOf(0) },
    voiceLevels = remember { androidx.compose.runtime.mutableStateListOf<Float>() },
    voicePlaying = remember { mutableStateOf(false) },
    voicePosMs = remember { mutableIntStateOf(0) },
    voiceDurationMs = remember { mutableIntStateOf(1) },
    voicePlayer = remember { mutableStateOf<android.media.MediaPlayer?>(null) }
)

/**
 * The lines that can sit above a message in the thread: the day it belongs to, where the
 * unread start, and where a jump landed. One place, so the three never drift apart.
 */
@Composable
internal fun ThreadMarks(
    dayLabel: String,
    isFirstNew: Boolean,
    newCount: Int,
    isJumpTarget: Boolean,
    lang: AppLanguage
) {
    if (dayLabel.isNotEmpty()) ChatDayDivider(dayLabel, lang)
    if (isFirstNew) {
        // One message, two, three to ten, eleven and up: the Arabic count has its own
        // forms (review, ١٥ ديسمبر).
        ChatDayDivider(com.manzouma.app.data.newMessagesLabel(newCount, lang), lang)
    }
    if (isJumpTarget) {
        ChatDayDivider(BiText("الرسالة الأصلية", "The original message").get(lang), lang)
    }
}

/**
 * The composer's one control in its two states. The condition that picks between them is
 * read here, inside this small composable, so a letter typed recomposes the control and
 * not the page it sits on.
 */
@Composable
internal fun ComposerActionSwitch(
    hasText: () -> Boolean,
    // A note is recording or waiting: the control is the note's own send, whatever is typed.
    holdMic: Boolean,
    send: @Composable () -> Unit,
    mic: @Composable () -> Unit
) {
    if (hasText() && !holdMic) send() else mic()
}

/** The field's placeholder, read on its own so typing does not recompose the page. */
@Composable
internal fun ComposerPlaceholder(empty: () -> Boolean, lang: AppLanguage) {
    if (empty()) {
        Text(
            text = BiText("اكتب لنورا", "Message Nora").get(lang),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.62f)
        )
    }
}

/** The character counter near the ceiling, read on its own for the same reason. */
@Composable
internal fun ComposerCounter(length: () -> Int) {
    val count = length()
    if (count > 3500) {
        Text(
            text = "$count / $MAX_MESSAGE_LENGTH",
            style = MaterialTheme.typography.labelSmall,
            color = if (count >= MAX_MESSAGE_LENGTH) {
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

/**
 * The live wave: it reads the recording's levels and the playback's position where it
 * draws them, so the ticks land on this bar and nothing above it.
 */
@Composable
internal fun VoiceWaveLive(
    levels: androidx.compose.runtime.snapshots.SnapshotStateList<Float>,
    posMs: MutableIntState,
    durationMs: MutableIntState,
    recording: Boolean,
    modifier: Modifier = Modifier,
    onSeek: ((Float) -> Unit)? = null
) {
    val progress = if (recording) {
        1f
    } else {
        (posMs.intValue.toFloat() / durationMs.intValue.toFloat()).coerceIn(0f, 1f)
    }
    VoiceWave(levels = levels.toList(), progress = progress, modifier = modifier, onSeek = onSeek)
}

/** The note's clock, read on its own: it ticks every second while he records. */
@Composable
internal fun VoiceClock(
    recording: Boolean,
    recordSeconds: MutableIntState,
    posMs: MutableIntState
) {
    Text(
        text = clockLabel(if (recording) recordSeconds.intValue else posMs.intValue / 1000),
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.7f),
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.widthIn(min = 34.dp)
    )
}

internal class MenuEntry(
    val ar: String,
    val en: String,
    val tag: String,
    val color: Color,
    val run: () -> Unit
) {
    fun label(lang: com.manzouma.app.data.AppLanguage): String =
        if (lang == com.manzouma.app.data.AppLanguage.AR) ar else en
}

/**
 * The message's own commands, in one place: what the menu offers and in what order. Split
 * out of the menu itself so the menu draws a list it is handed instead of carrying seven
 * callbacks of its own.
 */
internal fun menuEntries(
    message: ChatMessage,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDeleteAttachment: () -> Unit,
    onDeleteForMe: () -> Unit,
    onSelect: () -> Unit,
    onSelectText: () -> Unit,
    onForward: () -> Unit,
    onDetails: () -> Unit,
    onStar: () -> Unit,
    starred: Boolean,
    onReplies: () -> Unit
): List<MenuEntry> {
    return buildList {
            add(MenuEntry("نسخ", "Copy", "chat_action_copy", Color.White) { onCopy() })
            val voiceNote = message.attachment?.kind == ChatAttachmentKind.VOICE
            // A voice note has one delete, not two: «حذف» takes the message and its audio
            // together. The separate «حذف الملف» stays for pictures and files, where the
            // words are the message and the file is something it carries.
            if (message.attachment != null && !voiceNote) {
                add(
                    MenuEntry(
                        "حذف الملف", "Delete the file", "chat_action_delete_file",
                        Color(0xFFFFB4A9)
                    ) { onDeleteAttachment() }
                )
            }
            // «تعديل»: his own words can be changed after sending (Ahmed, ١٤ ديسمبر), but
            // the command never made it into this list (review, ١٥ ديسمبر).
            if (!message.isFromNora && !message.deletedForAll) {
                add(MenuEntry("تعديل", "Edit", "chat_action_edit", Color(0xFF35D6F2)) { onEdit() })
            }
            add(MenuEntry("حذف", "Delete", "chat_action_delete", Color(0xFFFF6B6B)) { onDeleteForMe() })
            add(MenuEntry("تحديد", "Select", "chat_action_select", Color(0xFF35D6F2)) { onSelect() })
            // بند ٢٢: الضغط المطول بيفتح القايمة، ومنها الكلام نفسه يتحدد ويتنسخ. A voice note
            // has no words of its own, so «تحديد نص» is not offered there: it would read as a
            // second «تحديد» and there would be nothing to select.
            val hasText = message.text.ar.isNotBlank() || message.text.en.isNotBlank()
            if (hasText) {
                add(
                    MenuEntry(
                        "تحديد نص", "Select text", "chat_action_select_text",
                        Color(0xFF35D6F2)
                    ) { onSelectText() }
                )
            }
            // بند ٦: تحويل — نسخة من الرسالة في الشات نفسه، ومكتوب فوقها من مين.
            add(MenuEntry("تحويل", "Forward", "chat_action_forward", Color(0xFF35D6F2)) { onForward() })
            // شاشة التفاصيل: الوقت الكامل والحالة ومعلومات المرفق.
            add(MenuEntry("تفاصيل", "Details", "chat_action_details", Color.White) { onDetails() })
            // نجمة/مفضلة: علامة على الرسالة، مش تغيير فيها.
            // كل الردود على الرسالة، في شيت واحد.
            add(MenuEntry("الردود", "Replies", "chat_action_replies", Color(0xFF35D6F2)) { onReplies() })
            add(
                MenuEntry(
                    if (starred) "شيل النجمة" else "نجمة",
                    if (starred) "Unstar" else "Star",
                    "chat_action_star",
                    Color(0xFFFFD166)
                ) { onStar() }
            )
        }
}
