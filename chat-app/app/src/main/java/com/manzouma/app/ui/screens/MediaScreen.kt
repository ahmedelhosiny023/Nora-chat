package com.manzouma.app.ui.screens

import androidx.core.net.toUri
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMediaStore
import com.manzouma.app.data.MediaItem
import com.manzouma.app.data.MediaKind
import com.manzouma.app.data.mediaItems
import com.manzouma.app.ui.ChatSlice
import com.manzouma.app.ui.components.BackRow
import com.manzouma.app.ui.components.BackPill
import com.manzouma.app.ui.components.ConfirmDialog
import com.manzouma.app.ui.components.LiquidGlassSurface
import com.manzouma.app.ui.components.ManzumaScreenBackdrop
import com.manzouma.app.ui.components.Motion
import com.manzouma.app.ui.components.springPressable
import com.manzouma.app.ui.components.statusBarBand
import com.manzouma.app.ui.icons.LocalIcons

/**
 * The chat's media library (Ahmed): every photo, video, voice note, file and link he sent,
 * in five tabs of their own, and each tab can be emptied on its own. Photos and videos are
 * a grid, the way WhatsApp shows them; audio, files and links are rows with the name, the
 * date and the size.
 *
 * The page opens from her photo in the chat header and closes back onto it.
 */
@Composable
fun MediaScreen(
    uiState: ChatSlice,
    store: ChatMediaStore,
    onClose: () -> Unit,
    // A file's delete: the page asks, the model removes the file and drops the attachment.
    onDelete: (List<MediaItem>) -> Unit = {},
    // The preview's two ways back into the chat: send this item into the thread as a
    // message of its own, or go to the message it came from.
    onSend: (MediaItem) -> Unit = {},
    onOpenMessage: (MediaItem) -> Unit = {},
    progress: () -> Float = { 1f }
) {
    val lang = uiState.language
    // The phone's context, for the gallery and the share sheet.
    val libraryContext = androidx.compose.ui.platform.LocalContext.current
    // Read once per change: the library is small and the page is still. The read used to run
    // on every recomposition of the page — a file length per attachment, a link scan per
    // message, and the duplicate sweep — so picking a tab or an item re-read the whole chat
    // (١٧ ديسمبر).
    val libraryRevision = store.revision
    val all = remember(uiState.chatMessages, libraryRevision, lang) {
        mediaItems(uiState.chatMessages, store, lang)
    }
    // Everything the page remembers lives in one holder: which tab, the order, what is
    // picked, the open item and the delete window. One place, one set of keys.
    val screen = remember {
        MediaScreenState(
            initialTab = runCatching { MediaKind.valueOf(HarnessHooks.renderMediaPreviewKind) }
                .getOrDefault(MediaKind.IMAGE),
            initialSelected = if (HarnessHooks.renderMediaSelected > 0) {
                all.take(HarnessHooks.renderMediaSelected).map { it.id }.toSet()
            } else {
                emptySet()
            },
            initialPreview = when {
                HarnessHooks.renderMediaPreviewKind.isNotBlank() -> all.firstOrNull {
                    it.kind.name == HarnessHooks.renderMediaPreviewKind
                }
                HarnessHooks.renderMediaPreview -> all.firstOrNull()
                else -> null
            },
            initialConfirming = HarnessHooks.renderMediaConfirm,
            initialSeedKept = HarnessHooks.renderMediaSelected > 0
        )
    }
    val shown = remember(all, screen.tab, screen.sortBy) { itemsForTab(all, screen.tab, screen.sortBy) }
    // The system back closes the preview first, then the page: it never skips a step.
    androidx.activity.compose.BackHandler(enabled = screen.preview != null) {
        screen.preview = null
    }
    // A tab keeps its own selection: switching tabs drops what was picked on the other one,
    // so a delete never reaches across a tab he is not looking at. The first pass keeps
    // whatever a render seeded; every tab change after that clears it.
    LaunchedEffect(screen.tab) {
        if (screen.seedKept) screen.seedKept = false else screen.selected = emptySet()
    }

    // The backdrop does not zoom: his word, 30 Dec - «شيليها خالص مش عايزها».
    ManzumaScreenBackdrop(strictSolidBelow40 = true) {
        // The empty space belongs to the page. This layer sits under the content and takes
        // the taps that land on nothing, so they stop here instead of reaching the chat
        // behind and starting its mic (Ahmed). Controls are drawn above it, so they keep
        // their own presses untouched — a consumer over the whole tree swallowed them.
        MediaFloor()
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            MediaHeader(lang = lang, onClose = onClose)

            // The five tabs, each with what it holds, so the empty ones read as empty.
            // The five tabs share the width: five slots of equal size, so every name is
            // whole and none is cut at either edge (Ahmed).
            MediaTabs(
                all = all,
                preview = screen.preview,
                tab = screen.tab,
                lang = lang,
                onSelect = { kind -> screen.tab = kind }
            )

            // One strip over the grid: the library's size on the start side, the delete
            // button in the middle, and «تحديد الكل» on the end side. The delete used to sit
            // under the grid, where a full library pushed it off the screen (Ahmed), and
            // «تحديد الكل» was plain text; both are buttons here, and delete only appears
            // الترتيب: أربع طرق، واحدة شغالة في كل مرة (بند ٨٢).
            MediaSortRow(
                sortBy = screen.sortBy,
                lang = lang,
                onSelect = { key -> screen.sortBy = key }
            )
            // while something is picked.
            MediaActionStrip(
                lang = lang,
                all = all,
                shown = shown,
                selected = screen.selected,
                allPicked = shown.isNotEmpty() && screen.selected.size == shown.size,
                libraryContext = libraryContext,
                onSaved = { note -> screen.savedNote = note },
                onDelete = { screen.confirming = true },
                onToggleSelectAll = {
                    screen.selected =
                        if (shown.isNotEmpty() && screen.selected.size == shown.size) emptySet()
                        else shown.map { it.id }.toSet()
                }
            )
            screen.savedNote?.let { note -> MediaSavedNote(note) }

            MediaGrid(lang = lang, shown = shown, screen = screen)

    }
        // The item itself, opened by a tap: what it is, and the three things he can do
        // with it — answer the message, delete it, or go to it in the chat.
        screen.preview?.let { item ->
            MediaPreviewBlock(
                item = item,
                lang = lang,
                fromBounds = screen.openFrom,
                onClose = {
                    screen.preview = null
                    screen.openFrom = null
                },
                onSend = {
                    screen.preview = null
                    onSend(item)
                },
                onDelete = {
                    screen.preview = null
                    screen.selected = setOf(item.id)
                    screen.confirming = true
                },
                onOpenMessage = {
                    screen.preview = null
                    onOpenMessage(item)
                }
            )
        }

        // The confirmation: the app's one window, so a delete reads the same here as it
        // does on the task board.
        if (screen.confirming) {
            MediaDeleteConfirm(
                lang = lang,
                onConfirm = {
                    val picked = shown.filter { it.id in screen.selected }
                    val links = picked.filter { it.kind == MediaKind.LINK }
                    if (links.isNotEmpty()) store.hide(links.map { it.id })
                    val files = picked.filter { it.kind != MediaKind.LINK }
                    if (files.isNotEmpty()) onDelete(files)
                    screen.selected = emptySet()
                    screen.confirming = false
                },
                onDismiss = { screen.confirming = false }
            )
        }
    }
}


private fun tabLabel(kind: MediaKind, lang: AppLanguage): String = when (kind) {
    MediaKind.IMAGE -> BiText("صور", "Photos").get(lang)
    MediaKind.VIDEO -> BiText("فيديوهات", "Videos").get(lang)
    MediaKind.VOICE -> BiText("صوت", "Audio").get(lang)
    MediaKind.FILE -> BiText("ملفات", "Files").get(lang)
    MediaKind.LINK -> BiText("لينكات", "Links").get(lang)
}

/** One tab: its name, and what it is holding — the size, or the count when there is none. */
@Composable
private fun MediaTab(
    label: String,
    count: Int,
    sizeLabel: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // The same glass as the rows and the strip: the app's body, rim and halo. The picked
    // tab carries the lit cyan rim, the rest keep the quiet one, so the set reads as one
    // material and the choice is still obvious (Ahmed).
    LiquidGlassSurface(
        modifier = modifier
            .springPressable(onClick = onClick)
            .testTag(tag),
        cornerRadius = 14.dp,
        rimGlow = true,
        controlStyle = selected
    ) {
        // The tab is its name and nothing else: a count under it read as a stray dot at
        // this size, and the library's own line below already carries the size (Ahmed).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

/** A count in the app's own digits: «٠», «٣», «١٢». */
private fun Int.toArabicDigits(): String = toLong().toArabicDigits()

private fun Long.toArabicDigits(): String =
    toString().map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")

/**
 * The app's one press effect, on a control that also answers a long press: the same dip
 * and the same spring as every other button, with the selection on the hold.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun rememberPressInteraction(): Pair<androidx.compose.foundation.interaction.MutableInteractionSource, Float> {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) Motion.PRESS_SCALE else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.55f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "press"
    )
    return source to scale
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MediaCell(
    item: MediaItem,
    picked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {}
) {
    // Decoded off the main thread and kept: decoding inside composition made a library of
    // large photos stutter while scrolling. A still is one frame, so a render can ask for
    // a proof thumbnail instead of waiting on a decoder it does not have.
    val context = LocalContext.current
    val (interaction, pressScale) = rememberPressInteraction()
    val thumbState = produceState(
        initialValue = if (HarnessHooks.renderMediaThumbs) proofThumb() else MediaThumbs.peek(item.path),
        item.path,
        item.kind
    ) {
        value = MediaThumbs.load(item.path, item.kind, context.cacheDir)
    }
    val thumb = thumbState.value
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0B1A24))
            .border(
                if (picked) 2.dp else 1.dp,
                if (picked) Color(0xFF35D6F2) else Color.White.copy(alpha = 0.10f),
                RoundedCornerShape(10.dp)
            )
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("media_cell_${item.id}")
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(6.dp)
            )
        }
        if (picked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF35D6F2)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = LocalIcons.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF04121B),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/** One row in audio, files or links: the name, the date and the size. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MediaRow(
    item: MediaItem,
    picked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {}
) {
    val (interaction, pressScale) = rememberPressInteraction()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (picked) Color(0xFF123243).copy(alpha = 0.92f) else Color(0xFF0B1A24).copy(alpha = 0.78f))
            .border(
                if (picked) 1.5.dp else 1.dp,
                if (picked) Color(0xFF35D6F2).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(16.dp)
            )
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("media_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOf(item.date, sizeLabel(item)).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f)
            )
        }
        if (picked) {
            Icon(
                imageVector = LocalIcons.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF35D6F2),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * A size, kept in one direction: the number then its unit. Inside an Arabic line the
 * bidi algorithm put the unit first («KB 539»), so the pair is wrapped in a left-to-right
 * embedding and the number always leads.
 */
private fun sizeOf(items: List<MediaItem>): String {
    val bytes = items.sumOf { it.sizeBytes }
    if (bytes <= 0L) return ""
    // The digits are the app's own Arabic ones, the unit stays as it is: «١٫٢ MB». The
    // decimal point is the Arabic one, so the pair never reads as two numbers.
    val text = when {
        bytes < 1024 -> "${bytes.toArabicDigits()} B"
        bytes < 1024 * 1024 -> "${(bytes / 1024).toArabicDigits()} KB"
        else -> "%.1f".format(bytes / (1024.0 * 1024.0))
            .replace('.', '٫')
            .map { if (it in '0'..'9') '٠' + (it - '0') else it }
            .joinToString("") + " MB"
    }
    return "\u202A$text\u202C"
}

private fun sizeLabel(item: MediaItem): String = when {
    item.durationMs > 0 -> {
        val total = item.durationMs / 1000
        "%d:%02d".format(total / 60, total % 60)
    }
    else -> sizeOf(listOf(item))
}

/**
 * The library's thumbnails: decoded once on IO and kept by path, so scrolling back over a
 * photo costs nothing. A video's first frame is written to the cache directory and read
 * from there next time, which is cheaper than pulling it out of the file again.
 */
private object MediaThumbs {
    private val cache = mutableStateMapOf<String, ImageBitmap?>()

    fun peek(path: String): ImageBitmap? = cache[path]

    suspend fun load(path: String, kind: MediaKind, cacheDir: java.io.File?): ImageBitmap? {
        if (cache.containsKey(path)) return cache[path]
        val decoded = withContext(Dispatchers.IO) {
            if (kind == MediaKind.VIDEO) videoFrame(path, cacheDir) else decodeImage(path)
        }
        cache[path] = decoded
        return decoded
    }
}

/** The still that stands in for a real thumbnail when a render has no decoder. */
private var proofBitmap: ImageBitmap? = null
private fun proofThumb(): ImageBitmap? = proofBitmap ?: runCatching {
    val size = 200
    val bitmap = ImageBitmap(size, size)
    val canvas = androidx.compose.ui.graphics.Canvas(bitmap)
    val paint = androidx.compose.ui.graphics.Paint()
    paint.color = Color(0xFF1B4B63)
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    paint.color = Color(0xFF35D6F2)
    canvas.drawCircle(
        androidx.compose.ui.geometry.Offset(size * 0.32f, size * 0.34f),
        size * 0.20f,
        paint
    )
    paint.color = Color(0xFF7FE3A1)
    canvas.drawRect(0f, size * 0.68f, size.toFloat(), size.toFloat(), paint)
    bitmap
}.getOrNull().also { proofBitmap = it }

/**
 * A picture in the library, read once and kept: the same cache the thread uses, under its
 * own key, so opening the library a second time costs nothing and scrolling it never
 * decodes the same file twice.
 */
private fun decodeImage(path: String): ImageBitmap? {
    val key = "lib:$path"
    chatImageCache.get(key)?.let { return it }
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 360) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()
    }.getOrNull()?.also { chatImageCache.put(key, it) }
}

private fun videoFrame(path: String, cacheDir: java.io.File?): ImageBitmap? = runCatching {
    // A stored frame first: the cache directory keeps one per file, so a scroll never pays
    // for MediaMetadataRetriever twice.
    val stored = cacheDir?.let {
        java.io.File(java.io.File(it, "thumbs").apply { mkdirs() }, "${path.hashCode()}.png")
    }
    if (stored != null && stored.isFile) {
        BitmapFactory.decodeFile(stored.absolutePath)?.asImageBitmap()?.let { return it }
    }
    val retriever = android.media.MediaMetadataRetriever()
    retriever.setDataSource(path)
    val frame = retriever.getFrameAtTime(0)
    retriever.release()
    if (frame != null && stored != null) {
        runCatching {
            stored.outputStream().use { out -> frame.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, out) }
        }
        .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:videoFrame failed", it) }
    }
    frame?.asImageBitmap()
}.getOrNull()

/**
 * A control on the library's top strip: the app's glass body with a lit rim in its own
 * colour and the shared press, small enough to sit beside the size line. Delete and
 * «تحديد الكل» both use it, so the strip reads as one material.
 */
@Composable
private fun MediaPill(
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .springPressable(onClick = onClick)
            .testTag(tag),
        cornerRadius = 50.dp,
        rimGlow = true
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

/**
 * The item he opened: a big look at it, then the three things he can do — answer the
 * message it came in, delete it, or go to it in the chat. A tap outside closes it.
 */
@Composable
private fun MediaPreview(
    item: MediaItem,
    lang: AppLanguage,
    // The cell the card grows out of, and shrinks back into when it closes.
    fromBounds: androidx.compose.ui.geometry.Rect? = null,
    onClose: () -> Unit,
    onSend: () -> Unit,
    onDelete: () -> Unit,
    onOpenMessage: () -> Unit
) {
    // The card opens out of the cell he touched and closes back into it: a spring on the
    // way in, a quick tween on the way out, then the page lets go of the item.
    val progress = remember {
        androidx.compose.animation.core.Animatable(if (HarnessHooks.renderStatic) 1f else 0f)
    }
    var leaving by remember { mutableStateOf(false) }
    var cardOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var cardSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    LaunchedEffect(Unit) {
        if (HarnessHooks.renderStatic) return@LaunchedEffect
        progress.animateTo(
            1f,
            androidx.compose.animation.core.spring(
                dampingRatio = 0.86f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(leaving) {
        if (leaving) {
            progress.animateTo(1f.let { 0f }, androidx.compose.animation.core.tween(200))
            onClose()
        }
    }
    val startScale = if (cardSize.width > 0 && fromBounds != null) {
        (fromBounds.width / cardSize.width.toFloat()).coerceIn(0.15f, 1f)
    } else {
        0.82f
    }
    val startOffset = if (cardSize.width > 0 && fromBounds != null) {
        androidx.compose.ui.geometry.Offset(
            fromBounds.center.x - (cardOrigin.x + cardSize.width / 2f),
            fromBounds.center.y - (cardOrigin.y + cardSize.height / 2f)
        )
    } else {
        androidx.compose.ui.geometry.Offset.Zero
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // A soft scrim, not a flat sheet: darker at the edges, lighter where the card
            // sits, so nothing reads as a hard band across the page (Ahmed).
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.88f),
                        Color.Black.copy(alpha = 0.70f),
                        Color.Black.copy(alpha = 0.88f)
                    )
                )
            )
            .pointerInput(Unit) { detectTapGestures { leaving = true } }
            .testTag("media_preview")
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .onGloballyPositioned {
                    cardOrigin = it.positionInRoot()
                    cardSize = it.size
                }
                .graphicsLayer {
                    val p = progress.value
                    scaleX = startScale + (1f - startScale) * p
                    scaleY = startScale + (1f - startScale) * p
                    translationX = startOffset.x * (1f - p)
                    translationY = startOffset.y * (1f - p)
                    alpha = p.coerceIn(0f, 1f)
                }
                .pointerInput(Unit) { detectTapGestures { } },
            cornerRadius = 22.dp,
            rimGlow = true,
            // No top sheen on a card this wide: it stretches into a long arc (Ahmed).
            sheen = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(item.date, sizeLabel(item)).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f)
                )
                // Each kind gets the body it deserves: the picture itself, a player for a
                // video or a voice note, and for a file or a link what it is plus the way
                // to open it.
                when (item.kind) {
                    MediaKind.IMAGE -> ImageBody(item, lang)
                    MediaKind.VIDEO -> VideoBody(item, lang)
                    MediaKind.VOICE -> VoiceBody(item, lang)
                    MediaKind.FILE -> OpenBody(item, lang, openLabel = BiText("افتح الملف", "Open file").get(lang))
                    MediaKind.LINK -> OpenBody(item, lang, openLabel = BiText("افتح", "Open").get(lang))
                }
                // التلات أزرار مسؤولية لوحدها.
                MediaPreviewActions(
                    lang = lang,
                    onSend = onSend,
                    onDelete = onDelete,
                    onOpenMessage = onOpenMessage
                )
            }
        }
    }
}

/** The card's three actions, the same size and place for every kind of item (Ahmed). */
@Composable
private fun MediaPreviewActions(
    lang: AppLanguage,
    onSend: () -> Unit,
    onDelete: () -> Unit,
    onOpenMessage: () -> Unit
) {
        // The three actions sit in the card's centre, at the same size and the same
        // place for every kind of item (Ahmed).
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaPill(
                label = BiText("إرسال", "Send").get(lang),
                accent = Color(0xFF7FE3A1),
                tag = "media_preview_reply",
                onClick = onSend
            )
            MediaPill(
                label = BiText("حذف", "Delete").get(lang),
                accent = Color(0xFFFF6B6B),
                tag = "media_preview_delete",
                onClick = onDelete
            )
            MediaPill(
                label = BiText("روح للرسالة", "Go to message").get(lang),
                accent = Color(0xFF35D6F2),
                tag = "media_preview_open",
                onClick = onOpenMessage
            )
        }
}

/** The picture itself, as large as the card allows. */
@Composable
private fun ImageBody(item: MediaItem, lang: AppLanguage) {
    val thumb = MediaThumbs.peek(item.path)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B1A24).copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = BiText("صورة", "Photo").get(lang),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}

/** A video that really plays: the picture, play and pause, and a bar he can drag. */
@Composable
private fun VideoBody(item: MediaItem, lang: AppLanguage) {
    var player by remember(item.path) { mutableStateOf<android.media.MediaPlayer?>(null) }
    var playing by remember(item.path) { mutableStateOf(false) }
    var positionMs by remember(item.path) { mutableIntStateOf(0) }
    var durationMs by remember(item.path) { mutableIntStateOf(0) }
    DisposableEffect(item.path) {
        onDispose { runCatching { player?.release() }.onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt: a guarded call failed", it) } }
    }
    LaunchedEffect(playing) {
        while (playing) {
            positionMs = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(150)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    android.view.SurfaceView(ctx).also { view ->
                        view.holder.addCallback(object : android.view.SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: android.view.SurfaceHolder) {
                                runCatching {
                                    val mp = android.media.MediaPlayer()
                                    mp.setDisplay(holder)
                                    mp.setDataSource(item.path)
                                    mp.prepare()
                                    durationMs = mp.duration
                                    mp.setOnCompletionListener {
                                        playing = false
                                        positionMs = 0
                                    }
                                    player = mp
                                }
                                .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:surfaceCreated failed", it) }
                            }

                            override fun surfaceChanged(
                                holder: android.view.SurfaceHolder,
                                format: Int,
                                width: Int,
                                height: Int
                            ) = Unit

                            override fun surfaceDestroyed(holder: android.view.SurfaceHolder) {
                                runCatching { player?.release() }
                                .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:surfaceDestroyed failed", it) }
                                player = null
                                playing = false
                            }
                        })
                    }
                }
            )
            if (!playing) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
        PlayerControls(
            playing = playing,
            positionMs = positionMs,
            durationMs = durationMs,
            lang = lang,
            onPlayPause = {
                runCatching {
                    val mp = player ?: return@runCatching
                    if (playing) mp.pause() else mp.start()
                    playing = !playing
                }
                .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:surfaceDestroyed failed", it) }
            },
            onSeek = { target ->
                positionMs = target
                runCatching { player?.seekTo(target) }
                .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:surfaceDestroyed failed", it) }
            }
        )
    }
}

/** A voice note with a real bar: play, pause, and drag to anywhere. */
@Composable
private fun VoiceBody(item: MediaItem, lang: AppLanguage) {
    var player by remember(item.path) { mutableStateOf<android.media.MediaPlayer?>(null) }
    var prepared by remember(item.path) { mutableStateOf(false) }
    var playing by remember(item.path) { mutableStateOf(false) }
    var positionMs by remember(item.path) { mutableIntStateOf(0) }
    var durationMs by remember(item.path) { mutableIntStateOf(item.durationMs.toInt()) }
    DisposableEffect(item.path) {
        onDispose { runCatching { player?.release() }.onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt: a guarded call failed", it) } }
    }
    LaunchedEffect(playing) {
        while (playing) {
            positionMs = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(150)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0B1A24).copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LocalIcons.GraphicEq,
                contentDescription = null,
                tint = Color(0xFF35D6F2).copy(alpha = 0.85f),
                modifier = Modifier.size(46.dp)
            )
        }
        PlayerControls(
            playing = playing,
            positionMs = positionMs,
            durationMs = durationMs,
            lang = lang,
            onPlayPause = {
                runCatching {
                    val mp = player ?: android.media.MediaPlayer().also { player = it }
                    if (playing) {
                        mp.pause()
                        playing = false
                    } else {
                        if (!prepared) {
                            mp.setDataSource(item.path)
                            mp.prepare()
                            durationMs = mp.duration
                            mp.setOnCompletionListener {
                                playing = false
                                positionMs = 0
                            }
                            prepared = true
                        }
                        mp.start()
                        playing = true
                    }
                }
                .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:VoiceBody failed", it) }
            },
            onSeek = { target ->
                positionMs = target
                runCatching { player?.seekTo(target) }
                .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:VoiceBody failed", it) }
            }
        )
    }
}

/** Play and pause, a draggable bar, and the two times: where he is, and how long it is. */
@Composable
private fun PlayerControls(
    playing: Boolean,
    positionMs: Int,
    durationMs: Int,
    lang: AppLanguage,
    onPlayPause: () -> Unit,
    onSeek: (Int) -> Unit
) {
    val total = if (durationMs > 0) durationMs else 1
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFF35D6F2).copy(alpha = 0.16f))
                .springPressable(onClick = onPlayPause)
                .testTag("media_player_toggle"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playing) LocalIcons.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) {
                    BiText("إيقاف", "Pause").get(lang)
                } else {
                    BiText("تشغيل", "Play").get(lang)
                },
                tint = Color(0xFF35D6F2),
                modifier = Modifier.size(20.dp)
            )
        }
        // The app's own bar, drawn here: a thin rounded track, a cyan fill, and a small
        // cyan thumb. Material's slider brought its own purple track and a stop indicator
        // that read as a second thumb.
        SeekBar(
            positionMs = positionMs,
            durationMs = durationMs,
            onSeek = onSeek,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${clock(positionMs)} / ${clock(durationMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f),
            maxLines = 1
        )
    }
}

/** Milliseconds as «١:٠٤», in the app's digits. */
private fun clock(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val text = "%d:%02d".format(total / 60, total % 60)
    return text.map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
}

/** A file or a link: what it is, and the button that opens it outside the app. */
@Composable
private fun OpenBody(item: MediaItem, lang: AppLanguage, openLabel: String) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B1A24).copy(alpha = 0.85f))
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = item.link ?: item.name,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        MediaPill(
            label = openLabel,
            accent = Color(0xFF35D6F2),
            tag = "media_preview_open_external",
            onClick = {
                runCatching {
                    val intent = if (item.kind == MediaKind.LINK) {
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            item.link.orEmpty().toUri()
                        )
                    } else {
                        val uri = androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            java.io.File(item.path)
                        )
                        android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                    context.startActivity(intent)
                }
                .onFailure { android.util.Log.w("Manzouma", "MediaScreen.kt:OpenBody failed", it) }
            }
        )
    }
}

/** A bar he can drag or tap anywhere on: the fill follows the finger, nothing else moves. */
@Composable
private fun SeekBar(
    positionMs: Int,
    durationMs: Int,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = if (durationMs > 0) durationMs else 1
    var widthPx by remember { mutableIntStateOf(1) }
    val fraction = (positionMs.toFloat() / total).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(total) {
                detectTapGestures { offset ->
                    onSeek((offset.x / widthPx * total).toInt().coerceIn(0, total))
                }
            }
            .pointerInput(total) {
                detectHorizontalDragGestures { change, _ ->
                    onSeek((change.position.x / widthPx * total).toInt().coerceIn(0, total))
                }
            }
            .testTag("media_player_seek"),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.18f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF35D6F2).copy(alpha = 0.9f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(28.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF35D6F2))
            )
        }
    }
}

/** The page's header: the back circle every page carries, and the title. */
@Composable
private fun MediaHeader(lang: AppLanguage, onClose: () -> Unit) {
Column(
    modifier = Modifier
        .fillMaxWidth()
        .statusBarBand()
        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 0.dp)
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        BackRow {
            BackPill(
                label = BiText("رجوع", "Back").get(lang),
                onClick = onClose,
                testTag = "media_back"
            )
        }
    }
    // The title sits under the back row, not beside it — the same offset the memory and
    // connections pages use, so every page starts at the same line.
    Text(
        text = BiText("الميديا", "Media").get(lang),
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp, start = 16.dp, end = 16.dp)
    )
}
}

/** The four tabs, each with what it holds, so an empty one reads as empty. */
@Composable
private fun MediaTabs(
    all: List<MediaItem>,
    preview: MediaItem?,
    tab: MediaKind,
    lang: AppLanguage,
    onSelect: (MediaKind) -> Unit
) {
Row(
    modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp)
) {
    // Four tabs: photos, videos, files and links. The voice notes stay in the
    // chat and are not a library tab (Ahmed).
    MediaKind.entries.filter { it != MediaKind.VOICE }.forEach { kind ->
        val held = all.filter { it.kind == kind }
        MediaTab(
            label = tabLabel(kind, lang),
            count = held.count { true },
            sizeLabel = sizeOf(held),
            // While an item is open its own tab is the lit one, whatever the
            // strip was on before.
            selected = kind == (preview?.kind ?: tab),
            tag = "media_tab_${kind.name.lowercase()}",
            modifier = Modifier.weight(1f),
            onClick = { onSelect(kind) }
        )
    }
}
}

/** The order the library is read in: four ways, one at a time (بند ٨٢). */
@Composable
private fun MediaSortRow(sortBy: String, lang: AppLanguage, onSelect: (String) -> Unit) {
Row(
    modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(androidx.compose.foundation.rememberScrollState())
        .padding(start = 14.dp, end = 12.dp, bottom = 6.dp)
        .testTag("media_sort"),
    horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
    listOf(
        "newest" to BiText("الأحدث", "Newest"),
        "oldest" to BiText("الأقدم", "Oldest"),
        "largest" to BiText("الأكبر", "Largest"),
        "smallest" to BiText("الأصغر", "Smallest")
    ).forEach { (key, label) ->
        val on = sortBy == key
        MediaPill(
            label = label.get(lang),
            accent = if (on) Color(0xFF35D6F2) else Color.White.copy(alpha = 0.5f),
            tag = "media_sort_$key",
            onClick = { onSelect(key) }
        )
    }
}
}

/** The strip over the grid: the library and its size, and what a selection can do. */
@Composable
private fun MediaActionStrip(
    lang: AppLanguage,
    all: List<MediaItem>,
    shown: List<MediaItem>,
    selected: Set<String>,
    allPicked: Boolean,
    libraryContext: android.content.Context,
    onSaved: (String) -> Unit,
    onDelete: () -> Unit,
    onToggleSelectAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 12.dp, top = 2.dp, bottom = 8.dp)
            .heightIn(min = 34.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val sizeText = sizeOf(all)
        Text(
            // الفاصل بيتحط بس لما يبقى فيه حجم: مكتبة فاضية كانت بتطبع «المكتبة ·» بنقطة معلقة.
            text = BiText(
                if (sizeText.isEmpty()) "المكتبة" else "المكتبة · $sizeText",
                if (sizeText.isEmpty()) "Library" else "Library · $sizeText"
            ).get(lang),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.6f),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .testTag("media_total")
        )
        if (selected.isNotEmpty()) {
            // «حفظ»: the picked pictures and videos go into the phone's gallery,
            // and the strip says how many landed (Ahmed, بند ١١).
            MediaPill(
                label = BiText("حفظ", "Save").get(lang),
                accent = Color(0xFF8BE28B),
                tag = "media_save",
                onClick = {
                    val picked = shown.filter { it.id in selected }
                    var saved = 0
                    picked.forEach { item ->
                        val isVideo = item.kind == MediaKind.VIDEO
                        if (item.path.isNotBlank() && com.manzouma.app.data.GallerySaver.save(
                                context = libraryContext,
                                path = item.path,
                                isVideo = isVideo,
                                displayName = item.name
                            )
                        ) {
                            saved++
                        }
                    }
                    onSaved(
                        if (saved > 0) {
                            "$saved " + BiText("اتحفظوا في الجاليري", "saved to your gallery")
                                .get(lang)
                        } else {
                            BiText("مفيش حاجة اتحفظت", "Nothing was saved").get(lang)
                        }
                    )
                }
            )
            // «مشاركة»: the picked items go out through the phone's share sheet.
            MediaPill(
                label = BiText("مشاركة", "Share").get(lang),
                accent = Color(0xFF35D6F2),
                tag = "media_share",
                onClick = {
                    val picked = shown.filter { it.id in selected }
                    val files = picked.map { it.path }.filter { it.isNotBlank() }
                    val links = picked.mapNotNull { it.link }
                    if (files.isEmpty()) {
                        com.manzouma.app.data.ShareKit.shareText(
                            libraryContext,
                            links.joinToString("\n")
                        )
                    } else {
                        com.manzouma.app.data.ShareKit.shareFiles(
                            libraryContext,
                            files,
                            links.joinToString("\n")
                        )
                    }
                }
            )
            MediaPill(
                label = BiText("حذف", "Delete").get(lang),
                accent = Color(0xFFFF6B6B),
                tag = "media_delete",
                onClick = onDelete
            )
        }
        // «تحديد الكل» waits for a first pick too: with nothing picked the strip is
        // only the library and its size, so nothing offers to delete (Ahmed).
        if (selected.isNotEmpty()) {
            MediaPill(
                label = if (allPicked) {
                    BiText("إلغاء", "Clear").get(lang)
                } else {
                    BiText("تحديد الكل", "Select all").get(lang)
                },
                accent = Color(0xFF35D6F2),
                tag = "media_select_all",
                onClick = onToggleSelectAll
            )
        }
}
}

/** The library itself: a grid of pictures and videos, and a list for everything else. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.MediaGrid(
    lang: AppLanguage,
    shown: List<MediaItem>,
    screen: MediaScreenState
) {
    val tab = screen.tab
    val selected = screen.selected
    val cellBounds = screen.cellBounds
    val onOpen: (MediaItem, androidx.compose.ui.geometry.Rect?) -> Unit = { item, from ->
        screen.openFrom = from
        screen.preview = item
        screen.tab = item.kind
    }
    val onToggleSelected: (MediaItem) -> Unit = { item ->
        screen.selected = if (item.id in screen.selected) {
            screen.selected - item.id
        } else {
            screen.selected + item.id
        }
    }
    val onBounds: (String, androidx.compose.ui.geometry.Rect) -> Unit = { id, rect ->
        screen.cellBounds[id] = rect
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
    ) {
        if (shown.isEmpty()) {
            // النص على شريط زجاجي: على صورة فيها تفاصيل كان بالعافية يتقري.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.16f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 18.dp, vertical = 9.dp)
                    .testTag("media_empty")
            ) {
                Text(
                    text = BiText("مفيش حاجة هنا", "Nothing here yet").get(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
            }
        } else if (tab == MediaKind.IMAGE || tab == MediaKind.VIDEO) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("media_grid")
            ) {
                gridItems(shown, key = { it.id }) { item ->
                    MediaCell(
                        item = item,
                        picked = item.id in selected,
                        // A tap opens the item; while a selection is running it
                        // adds or drops one instead. A long press starts a
                        // selection with this item in it.
                        onClick = {
                if (selected.isEmpty()) onOpen(item, cellBounds[item.id])
                else onToggleSelected(item)
                        },
                        onLongClick = { onToggleSelected(item) },
                        onBounds = { rect -> onBounds(item.id, rect) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("media_list")
            ) {
                items(shown, key = { it.id }) { item ->
                    MediaRow(
                        item = item,
                        picked = item.id in selected,
                        onClick = {
                if (selected.isEmpty()) onOpen(item, null)
                else onToggleSelected(item)
                        },
                        onLongClick = { onToggleSelected(item) },
                        onBounds = { rect -> onBounds(item.id, rect) }
                    )
                }
            }
        }
    }
}

/** The open item, over the library, with what can be done to it. */
@Composable
private fun MediaPreviewBlock(
    item: MediaItem,
    lang: AppLanguage,
    fromBounds: androidx.compose.ui.geometry.Rect?,
    onClose: () -> Unit,
    onSend: () -> Unit,
    onDelete: () -> Unit,
    onOpenMessage: () -> Unit
) {
        MediaPreview(
            item = item,
            lang = lang,
            fromBounds = fromBounds,
            onClose = onClose,
            onSend = onSend,
            onDelete = onDelete,
            onOpenMessage = onOpenMessage
        )
}

/** The confirmation: the app's one window, so a delete reads the same here as on the board. */
@Composable
private fun MediaDeleteConfirm(lang: AppLanguage, onConfirm: () -> Unit, onDismiss: () -> Unit) {
        ConfirmDialog(
            // No count anywhere in this window: it is a confirmation, not a tally.
            title = BiText("تأكيد الحذف", "Confirm delete").get(lang),
            confirmLabel = BiText("حذف", "Delete").get(lang),
            cancelLabel = BiText("تراجع", "Back").get(lang),
            confirmColor = com.manzouma.app.ui.theme.StatusNeedsYou,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            confirmTag = "media_delete_confirm",
            cancelTag = "media_delete_cancel"
        )
}

/**
 * Everything the media page remembers while it is open: which tab, the order, what is
 * picked, where the open item came from, and the delete window. One holder instead of
 * fifteen remembers scattered through the page (١٦ ديسمبر).
 */
private class MediaScreenState(
    initialTab: MediaKind,
    initialSelected: Set<String>,
    initialPreview: MediaItem?,
    initialConfirming: Boolean,
    initialSeedKept: Boolean
) {
    var tab by androidx.compose.runtime.mutableStateOf(initialTab)
    var sortBy by androidx.compose.runtime.mutableStateOf("newest")
    var selected by androidx.compose.runtime.mutableStateOf(initialSelected)
    var savedNote by androidx.compose.runtime.mutableStateOf<String?>(null)
    var openFrom by androidx.compose.runtime.mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var preview by androidx.compose.runtime.mutableStateOf(initialPreview)
    var confirming by androidx.compose.runtime.mutableStateOf(initialConfirming)
    var seedKept by androidx.compose.runtime.mutableStateOf(initialSeedKept)
    val cellBounds =
        androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>()
}

/** The tab's items, in the order he chose (بند ٨٢). */
private fun itemsForTab(all: List<MediaItem>, tab: MediaKind, sortBy: String): List<MediaItem> =
    all.filter { it.kind == tab }.let { items ->
        when (sortBy) {
            "oldest" -> items.reversed()
            "largest" -> items.sortedByDescending { it.sizeBytes }
            "smallest" -> items.sortedBy { it.sizeBytes }
            else -> items
        }
    }

/** «اتحفظوا في الجاليري»: what the last save did, under the strip. */
@Composable
private fun MediaSavedNote(note: String) {
    Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8BE28B),
                modifier = Modifier
                    .padding(start = 16.dp, bottom = 4.dp)
                    .testTag("media_save_result")
            )
}

/** The empty space belongs to the page: taps that land on nothing stop here. */
@Composable
private fun MediaFloor() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .testTag("media_floor")
    )
}
