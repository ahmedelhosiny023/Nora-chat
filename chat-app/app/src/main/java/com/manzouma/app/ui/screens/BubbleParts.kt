package com.manzouma.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatAttachment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.ui.components.Motion
import com.manzouma.app.ui.components.springPressable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp

/**
 * The pieces a chat bubble is made of. They live beside the page instead of inside it, so
 * the page and each piece can be changed on its own (١٧ ديسمبر).
 */

/** The first link in a line of words: built once, not on every call (١٧ ديسمبر). */
private val InlineLinkPattern = Regex("https?://[^\\s]+")

/**
 * The bubble's own surface: its path and tail, the search's ring, the selection's wash
 * and tick, and the lit top edge. Drawn in the bubble's own chain, at the same place it
 * was drawn before (١٧ ديسمبر).
 */
internal fun Modifier.bubbleSurface(
    isNora: Boolean,
    showTail: Boolean,
    mediaOnly: Boolean,
    carriesBlocks: Boolean,
    highlighted: Boolean,
    selected: Boolean,
    fill: androidx.compose.ui.graphics.Color
): Modifier = this
        // The bubble's shape, its rings and its gloss are built once per size and per flag,
        // not once per draw: a scrolling thread used to build a path, a stroke, two colours
        // and a brush for every visible bubble on every frame (١٧ ديسمبر).
        .drawWithCache {
            val path = bubblePath(
                size.width,
                size.height,
                tailOnRight = !isNora,
                // His decision, 30 Dec: ordinary rectangles, like the chat he talks to us in.
                // The capsule (radius = half the height) turned a tall message into a stadium
                // and the first and last lines fell outside its own shape; the tail was the
                // other half of that look. Both are gone.
                withTail = false,
                // A media bubble is the media's own rounded rectangle; a
                // voice note or a file keeps the capsule every message has.
                // A capsule is half the height, which is right for a line or two and wrong
                // for a long message: once the bubble is taller than it is wide, that radius
                // turns the top and bottom into semicircles and eats the first and last lines.
                // A tall bubble keeps the same material and becomes a rounded rectangle.
                maxCornerPx = if (mediaOnly) 18.dp.toPx() else 8.dp.toPx()
            )
            // The same glass family the cards, the rows and the composer carry:
            // a soft halo outside the bubble, its own rim, and a lit top edge
            // inside it. The bubble keeps its own colours — only the material
            // it is made of is the app's.
            // تليجرام: فقاعة مسطحة، لون واحد، من غير هالة ومن غير ريم.
            val cyan = Color(0xFF35D6F2)
            val ring = Stroke(width = 2.5.dp.toPx())
            val wash = cyan.copy(alpha = 0.16f)
            // The selection's tick: a disc on the corner away from the tail.
            val discRadius = 9.dp.toPx()
            val discX = if (isNora) discRadius * 0.7f else size.width - discRadius * 0.7f
            val discY = discRadius * 0.7f
            val tickWidth = 1.9.dp.toPx()
            val ink = Color(0xFF04141C)
            val gloss = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.10f),
                1f to Color.Transparent,
                startY = 0f,
                endY = size.height * 0.6f
            )
            onDrawBehind {
                drawPath(path, fill)
                // The search's mark: the same cyan the rest of the page lights with,
                // wider, over the bubble's own rim.
                if (highlighted) {
                    drawPath(path, cyan, style = ring)
                }
                // A message picked in the thread's selection carries the same cyan
                // the page lights with: a lit wash inside it, a ring on its own
                // edge, and a tick on the corner away from the tail. The bar above
                // the composer says how many are picked; this says which.
                if (selected) {
                    drawPath(path, wash)
                    drawPath(path, cyan, style = ring)
                    drawCircle(cyan, radius = discRadius, center = Offset(discX, discY))
                    drawLine(
                        ink,
                        Offset(discX - discRadius * 0.44f, discY + discRadius * 0.02f),
                        Offset(discX - discRadius * 0.10f, discY + discRadius * 0.34f),
                        tickWidth,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    drawLine(
                        ink,
                        Offset(discX - discRadius * 0.10f, discY + discRadius * 0.34f),
                        Offset(discX + discRadius * 0.46f, discY - discRadius * 0.32f),
                        tickWidth,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }
                clipPath(path) {
                    drawRect(brush = gloss)
                }
            }
        }

/**
 * The bubble's own two gestures, in the order they were: a long press opens the menu and
 * a tap dismisses it or picks the bubble, then the rightward swipe that answers. They are
 * a Modifier so the bubble keeps its own chain and the order does not move (١٧ ديسمبر).
 */
@Composable
internal fun Modifier.bubbleGestures(
    message: ChatMessage,
    rect: () -> androidx.compose.ui.geometry.Rect,
    onOpenMenu: (ChatMessage, () -> androidx.compose.ui.geometry.Rect) -> Unit,
    onDismissMenu: () -> Unit,
    selecting: Boolean,
    onToggleSelected: () -> Unit,
    onOpenTopic: (() -> Unit)?,
    bubbleScope: kotlinx.coroutines.CoroutineScope,
    dragX: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    swipeProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    onReply: (ChatMessage) -> Unit,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback
): Modifier = this
        .pointerInput(message.id) {
            detectTapGestures(
                // A bubble does not dip under a plain press (Ahmed, ١:١٢ ص):
                // the only press it answers is the long one that opens the
                // reactions.
                onLongPress = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenMenu(message, rect)
                },
                onTap = {
                    onDismissMenu()
                    when {
                        selecting -> onToggleSelected()
                        onOpenTopic != null -> onOpenTopic.invoke()
                    }
                }
            )
        }
        // Swipe to answer, one way only, with weight under the finger.
        // Ahmed: «خليه زي الواتساب أو الماسنجر» — one direction, the way both of
        // them draw it — and ٢:٥٢ ص: it was too sensitive. So the drag is
        // rightward only (a leftward drag moves nothing and answers nothing),
        // the bubble covers half the finger's distance, and the reply fires only
        // after REPLY_TRAVEL of finger travel, not at Signal's 64dp.
        .pointerInput(message.id) {
            var dragged = 0f
            var fired = false
            val travelPx = REPLY_TRAVEL.toPx()
            val maxPx = REPLY_MAX_DX.toPx()
            fun settle() {
                dragged = 0f
                fired = false
                bubbleScope.launch {
                    dragX.animateTo(0f, Motion.pressScale())
                    swipeProgress.snapTo(0f)
                }
            }
            detectHorizontalDragGestures(
                onDragStart = {
                    dragged = 0f
                    fired = false
                },
                // Released past the trigger: the reply is taken. Short of it,
                // nothing happened and the bubble springs home.
                onDragEnd = {
                    if (fired) onReply(message)
                    settle()
                },
                onDragCancel = { settle() }
            ) { _, amount ->
                // The gesture is rightward only: a drag the other way adds
                // nothing, so it never reaches the trigger and never replies.
                dragged = (dragged + amount).coerceAtLeast(0f)
                val progress = (dragged / travelPx).coerceIn(0f, 1f)
                val offset = if (dragged <= travelPx) {
                    dragged * REPLY_DAMP_BEFORE
                } else {
                    travelPx * REPLY_DAMP_BEFORE +
                        (dragged - travelPx) * REPLY_DAMP_AFTER
                }
                bubbleScope.launch {
                    dragX.snapTo(offset.coerceAtMost(maxPx))
                    swipeProgress.snapTo(progress)
                }
                if (!fired && dragged >= travelPx) {
                    fired = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }

/**
 * The bubble's content: the file or photo it carries, its words and their blocks, the
 * card under them when the message carries a link, and the old versions of an edited
 * message. Everything is drawn inside the bubble's own column (١٧ ديسمبر).
 */
@Composable
internal fun ColumnScope.BubbleBody(
    message: ChatMessage,
    lang: AppLanguage,
    searchWord: String,
    mediaOnly: Boolean,
    historyFor: String?,
    onToggleHistory: (String) -> Unit,
    onOpenMedia: (ChatAttachment) -> Unit,
    onOpenAlbum: (List<ChatAttachment>, Int) -> Unit,
    linkContext: android.content.Context
) {
    BubbleAttachments(
        message = message,
        lang = lang,
        onOpenMedia = onOpenMedia,
        onOpenAlbum = onOpenAlbum
    )
    val words = message.text.get(lang)
    // A message of nothing but emoji is drawn big (بند ٦١).
    val emojiOnly = words.isNotBlank() &&
        words.length <= 12 &&
        words.none { it.isLetterOrDigit() }
    // A message taller than the screen folds, and «اقرأ المزيد» opens it
    // where it stands (بند ٥٦).
    var folded by remember(message.id) { mutableStateOf(false) }
    var overflows by remember(message.id) { mutableStateOf(false) }
    // What the message carries: words, a block of code, a quote
    // (بند ١٩).
    val blocks = remember(words) { messageBlocks(words) }
    // The fold is by height, so it holds whatever the bubble carries
    // (Ahmed: 12 lines, the same look).
    val foldHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        (24.sp * 12).toPx()
    }
    var tallestPx by remember(message.id) { mutableIntStateOf(0) }
    if (words.isNotEmpty()) {
        BubbleWordsColumn(
            words = words,
            blocks = blocks,
            lang = lang,
            searchWord = searchWord,
            emojiOnly = emojiOnly,
            mediaOnly = mediaOnly,
            folded = folded,
            overflows = overflows,
            foldHeightPx = foldHeightPx,
            linkContext = linkContext,
            messageId = message.id,
            onMeasured = { h ->
                if (h > tallestPx) {
                    tallestPx = h
                    overflows = h > foldHeightPx + 2
                }
            }
        )
        BubbleReadMore(
            folded = folded,
            overflows = overflows,
            messageId = message.id,
            lang = lang,
            onToggle = { folded = !folded }
        )
    }
    BubbleLinkCard(messageId = message.id, words = words, linkContext = linkContext)
    BubbleEditHistory(
        edited = message.edited,
        editHistory = message.editHistory,
        messageId = message.id,
        lang = lang,
        showHistory = historyFor == message.id,
        onToggleHistory = onToggleHistory
    )
}

/** The words themselves: the blocks, the quote and the links, drawn in the bubble column (١٧ ديسمبر). */
@Composable
private fun BubbleWordsColumn(
    words: String,
    blocks: List<MessageBlock>,
    lang: AppLanguage,
    searchWord: String,
    emojiOnly: Boolean,
    mediaOnly: Boolean,
    folded: Boolean,
    overflows: Boolean,
    foldHeightPx: Float,
    linkContext: android.content.Context,
    messageId: String,
    onMeasured: (Int) -> Unit
) {
    // A link in the words is a link: each one opens on its own, in
    // the browser, and the rest of the line stays a line (Ahmed).
    // A link inside the words opens in a tab over the app (بند ٧٧).
    // Made once per context, not once per recomposition: a fresh handler object made every
    // text with a link in it recompose with the bubble (١٧ ديسمبر).
    val uriHandler = androidx.compose.runtime.remember(linkContext) {
        object : androidx.compose.ui.platform.UriHandler {
            override fun openUri(uri: String) {
                com.manzouma.app.data.ShareKit.openLink(
                    linkContext, uri
                )
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalUriHandler provides uriHandler
    ) {
    Column(
        modifier = Modifier
            // كارت الصورة بياخد عرضه بالكامل من غير هامش، فالكلام
            // اللي معاه بياخد هامشه بنفسه عشان يفضل جوه الفقاعة
            // (أحمد، ١٥ ديسمبر).
            .then(
                if (mediaOnly) {
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                } else {
                    Modifier
                }
            )
            .onSizeChanged { onMeasured(it.height) }
            .then(
                if (!folded && overflows) Modifier
                    .heightIn(
                        max = with(androidx.compose.ui.platform.LocalDensity.current) {
                            foldHeightPx.toDp()
                        }
                    )
                    .clipToBounds()
                else Modifier
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MessageBlock.Words -> Text(
                    text = remember(block.text, searchWord) {
                        richWords(block.text, searchWord)
                    },
                    // The words never paint past the bubble (Ahmed, 30 Dec): a long number or
                    // one unbroken word used to push the edge out. They wrap inside the room
                    // the bubble has, and anything that still cannot fit is clipped at that
                    // edge rather than drawn over the background.
                    softWrap = true,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
                    // Each paragraph picks its own direction: an
                    // English sentence with numbers and brackets
                    // inside an Arabic thread keeps its own order
                    // (Ahmed, بند ٥٣).
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDirection =
                            androidx.compose.ui.text.style.TextDirection.Content,
                        fontSize = if (emojiOnly) 34.sp else 16.sp
                    ),
                    color = Color.White
                )
                is MessageBlock.Code -> CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Ltr
                ) { Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x4D000000))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("chat_code_block_$messageId")
                ) {
                    Text(
                        text = block.text,
                        // Code reads left to right even inside an
                        // Arabic thread, and every line keeps its own
                        // indentation.
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            lineHeight = 18.sp,
                            textDirection =
                                androidx.compose.ui.text.style.TextDirection.Ltr,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start
                        ),
                        softWrap = false,
                        color = Color(0xFFE6F7FF),
                        modifier = Modifier
                            .horizontalScroll(
                                androidx.compose.foundation.rememberScrollState()
                            )
                    )
                } }
                is MessageBlock.Quote -> Row(
                    modifier = Modifier
                        .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                        .testTag("chat_quote_block_$messageId")
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF35D6F2).copy(alpha = 0.6f))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = remember(block.text, searchWord) {
                            richWords(block.text, searchWord)
                        },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDirection =
                                androidx.compose.ui.text.style.TextDirection.Content
                        ),
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}
}

/** «اقرأ المزيد» / «اقرأ أقل»: the one control the fold needs, on its own (١٧ ديسمبر). */
@Composable
private fun BubbleReadMore(
    folded: Boolean,
    overflows: Boolean,
    messageId: String,
    lang: AppLanguage,
    onToggle: () -> Unit
) {
if (overflows || folded) {
    Text(
        text = if (folded) {
            BiText("اقرأ أقل", "Show less").get(lang)
        } else {
            BiText("اقرأ المزيد", "Read more").get(lang)
        },
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFF35D6F2),
        modifier = Modifier
            .springPressable { onToggle() }
            .padding(top = 4.dp)
            .testTag("chat_read_more_$messageId")
    )
}
}

/**
 * The card under the words when the message carries a link: the domain alone, read off
 * the address itself, with no request made for it (Ahmed: a simple card, no network).
 */
@Composable
private fun BubbleLinkCard(
    messageId: String,
    words: String,
    linkContext: android.content.Context
) {
// ٢١: a link in the words gets its own card under them — the
// domain alone, read off the address itself, with no request made
// for it (Ahmed: a simple card, no network).
val firstLink = remember(words) {
    InlineLinkPattern.find(words)?.value
}
if (firstLink != null) {
    Row(
        modifier = Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x33FFFFFF))
            .springPressable {
                com.manzouma.app.data.ShareKit.openLink(
                    linkContext, firstLink
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("chat_link_card_$messageId"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = domainOf(firstLink),
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF35D6F2),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
}

/**
 * The bubble's own column: the message it answers, then its content. One place that says
 * what a bubble holds, in the order it holds it (١٧ ديسمبر).
 */
@Composable
internal fun BubbleContentColumn(
    message: ChatMessage,
    lang: AppLanguage,
    searchWord: String,
    mediaOnly: Boolean,
    quoted: ChatMessage?,
    quotedThumb: androidx.compose.ui.graphics.ImageBitmap?,
    onOpenQuoted: (ChatMessage) -> Unit,
    historyFor: String?,
    onToggleHistory: (String) -> Unit,
    onOpenMedia: (ChatAttachment) -> Unit,
    onOpenAlbum: (List<ChatAttachment>, Int) -> Unit,
    linkContext: android.content.Context
) {
    Column(modifier = Modifier) {
                    // بند ٦: رسالة محوّلة بتقول فوق كلامها من مين جت، بخط صغير باهت.
                    message.forwardedFrom?.let { from ->
                        Text(
                            text = com.manzouma.app.data.BiText("محوّل من $from", "Forwarded from $from")
                                .get(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            modifier = Modifier
                                .padding(bottom = 3.dp)
                                .testTag("chat_forwarded_${message.id}")
                        )
                    }
                    // The message this one answers, quoted inside it, over its own words
                    // (Ahmed، ١٣ ديسمبر).
                    quoted?.let { q ->
                        BubbleQuotedStrip(
                            q = q,
                            thumb = quotedThumb,
                            mediaOnly = mediaOnly,
                            messageId = message.id,
                            lang = lang,
                            onOpenQuoted = onOpenQuoted
                        )
                    }
                    BubbleBody(
                        message = message,
                        lang = lang,
                        searchWord = searchWord,
                        mediaOnly = mediaOnly,
                        historyFor = historyFor,
                        onToggleHistory = onToggleHistory,
                        onOpenMedia = onOpenMedia,
                        onOpenAlbum = onOpenAlbum,
                        linkContext = linkContext
                    )
                    // A button in the bubble: the vault's secure page, or its one-time copy
                    // link. Under the words, the same rectangle every other button uses, and
                    // the URL stays in the words above as a fallback. The secret is never here.
                    val actionLabel = message.actionLabel
                    val actionUrl = message.actionUrl
                    if (actionLabel != null && !actionUrl.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        TaskActionButton(
                            label = actionLabel.get(lang),
                            accent = Color(0xFF35D6F2),
                            cornerRadius = 14.dp,
                            // No fillMaxWidth: the bubble's own width comes from its words,
                            // and a child that demands the full row drags the text outside the
                            // background it is drawn on.
                            modifier = Modifier
                                .widthIn(min = 160.dp)
                                .heightIn(min = 48.dp),
                            onClick = {
                                runCatching { com.manzouma.app.data.ShareKit.openLink(linkContext, actionUrl) }
                            }
                        )
                    }
    }
}
