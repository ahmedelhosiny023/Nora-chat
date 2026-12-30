package com.manzouma.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import android.graphics.Bitmap
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatAttachment
import com.manzouma.app.data.ChatAttachmentKind
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.ui.ChatHost
import com.manzouma.app.ui.components.UiMotion
import com.manzouma.app.ui.screens.ChatPanel
import com.manzouma.app.ui.screens.HarnessHooks
import com.manzouma.app.ui.theme.ManzumaTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The standalone chat, photographed with the same route the original app uses: Robolectric
 * in native graphics mode, the real composable, a phone-sized window, PNG written to
 * build/shots. No emulator and no device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChatShotsTest {

    @get:Rule
    val rule = createComposeRule()

    private fun host(): ChatHost =
        ChatHost(CoroutineScope(Dispatchers.Unconfined), RuntimeEnvironment.getApplication())

    private fun shoot(name: String, deep: Boolean = false) {
        UiMotion.enabled = false
        HarnessHooks.renderStatic = true
        val host = host()
        if (deep) host.actions(onClose = {}).onToggleDeep()
        rule.setContent {
            ManzumaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B1A24))) {
                        ChatPanel(uiState = host.slice(), actions = host.actions(onClose = {}))
                    }
                }
            }
        }
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val out = File("build/shots").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { stream ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
        }
    }

    /**
     * Writes a thread the way the store read files before it sealed them.
     *
     * The keystore the store seals with is the phone's, and a test machine has none, so a
     * save here would quietly write nothing. The store still reads a plain file and seals it
     * on the next save, which is exactly the shape this writes.
     */
    private fun seedStore(dir: File, messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.sortedBy { it.seq }.forEach { message ->
            array.put(JSONObject().apply {
                put("id", message.id)
                put("ar", message.text.ar)
                put("en", message.text.en)
                put("nora", message.isFromNora)
                put("tAr", message.timeLabel.ar)
                put("tEn", message.timeLabel.en)
                put("seq", message.seq)
                put("sentAt", message.sentAt)
                message.topicId?.let { put("topicId", it) }
                message.actionLabel?.let {
                    put("aAr", it.ar)
                    put("aEn", it.en)
                }
                message.actionUrl?.let { put("aUrl", it) }
                message.attachment?.let { item ->
                    put("attachment", JSONObject().apply {
                        put("kind", item.kind.name)
                        put("path", item.path)
                        put("name", item.displayName)
                        put("duration", item.durationMs)
                    })
                }
            })
        }
        File(dir, "thread.json").writeText(array.toString())
    }

    /** A thread that carries a photo, a voice note, a file and a link, for the library. */
    private fun seedWithMedia() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "chat").apply { mkdirs() }
        val photo = File(dir, "photo.png")
        if (!photo.exists()) {
            val bitmap = Bitmap.createBitmap(320, 420, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.rgb(38, 92, 120))
            canvas.drawCircle(160f, 190f, 90f, android.graphics.Paint().apply {
                color = android.graphics.Color.rgb(240, 200, 120)
            })
            photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val voice = File(dir, "voice.m4a").apply { if (!exists()) writeBytes(ByteArray(4096)) }
        val pdf = File(dir, "invoice.pdf").apply { if (!exists()) writeBytes(ByteArray(8192)) }
        val now = System.currentTimeMillis()
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "m1",
                    text = BiText("شوف الصورة دي من المعرض", "Look at this from the gallery"),
                    isFromNora = false,
                    timeLabel = BiText("٩:٤٠ ص", "9:40"),
                    attachment = ChatAttachment(ChatAttachmentKind.IMAGE, photo.absolutePath, "photo.png"),
                    seq = 1,
                    sentAt = now - 600_000
                ),
                ChatMessage(
                    id = "m2",
                    text = BiText("", ""),
                    isFromNora = false,
                    timeLabel = BiText("٩:٤١ ص", "9:41"),
                    attachment = ChatAttachment(ChatAttachmentKind.VOICE, voice.absolutePath, "voice.m4a", 7_400),
                    seq = 2,
                    sentAt = now - 540_000
                ),
                ChatMessage(
                    id = "m3",
                    text = BiText("الفاتورة وصلت", "The invoice arrived"),
                    isFromNora = false,
                    timeLabel = BiText("٩:٤٢ ص", "9:42"),
                    attachment = ChatAttachment(ChatAttachmentKind.FILE, pdf.absolutePath, "invoice.pdf"),
                    seq = 3,
                    sentAt = now - 480_000
                ),
                ChatMessage(
                    id = "m4",
                    text = BiText("ده اللينك https://anghami.com/album/1234", "Here is the link https://anghami.com/album/1234"),
                    isFromNora = false,
                    timeLabel = BiText("٩:٤٣ ص", "9:43"),
                    seq = 4,
                    sentAt = now - 420_000
                )
            )
        )
    }

    /** A thread long enough that the list runs under the header at the top. */
    private fun seedLongThread() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "chat").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val lines = listOf(
            "صباح الخير يا نورا" to false,
            "صباح النور أحمد، كيفك اليوم؟" to true,
            "بدي رتّب يومي، عندي مكالمة مع المورّد الساعة ١١" to false,
            "تمام، سجّلتها وبذكّرك قبلها بربع ساعة" to true,
            "وفي شي تاني؟" to true,
            "بدي أعرف إذا وصل إيميل عن الفاتورة" to false,
            "لسا ما وصل شي من المورّد، آخر رسالة كانت مبارح عن الأسعار" to true,
            "طيب، بتابعها بنفسي" to false,
            "ماشي. بحاجة تانية؟" to true,
            "لا، خلصنا" to false,
            "تمام، يومك سعيد" to true
        )
        seedStore(
            dir,
            lines.mapIndexed { index, (text, fromNora) ->
                ChatMessage(
                    id = "s$index",
                    text = BiText(text, text),
                    isFromNora = fromNora,
                    timeLabel = BiText("٩:٠$index ص", "9:0$index"),
                    seq = index.toLong() + 1,
                    sentAt = now - (600_000L - index * 60_000L)
                )
            }
        )
    }

    private fun reset() {
        HarnessHooks.renderHeaderMenu = false
        HarnessHooks.renderPagesMenu = false
        HarnessHooks.renderMemoryOpen = false
        HarnessHooks.renderRemindersOpen = false
        HarnessHooks.renderConnectionsOpen = false
        HarnessHooks.renderSecurityOpen = false
        HarnessHooks.renderSettingsOpen = false
        HarnessHooks.renderTopicsOpen = false
        HarnessHooks.renderMediaOpen = false
        HarnessHooks.renderBubbleMenuFor = null
    }

    @Test
    fun theStandaloneChat() {
        shoot("01_chat")
        reset()
    }

    @Test
    fun theHeaderMenu() {
        HarnessHooks.renderHeaderMenu = true
        shoot("02_menu_deep_off")
        reset()
    }

    /** The pages icon's own menu: the three places this app has besides the chat. */
    @Test
    fun thePagesMenu() {
        HarnessHooks.renderPagesMenu = true
        shoot("12_pages_menu")
        reset()
    }

    @Test
    fun theHeaderMenuWithDeepOn() {
        HarnessHooks.renderHeaderMenu = true
        shoot("03_menu_deep_on", deep = true)
        reset()
    }

    /** Three facts the way the store holds them, written plain: the test machine has no keystore. */
    private fun seedMemory() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "nora").apply { mkdirs() }
        val now = System.currentTimeMillis()
        File(dir, "memory.json").writeText(
            """
            [
              {"id":"mem-1","text":"المورّد اسمه مجدي، وبيتابع على الواتساب.","source":"من كلامك","at":${now - 600_000}},
              {"id":"mem-2","text":"بيفضّل الاجتماعات بعد الظهر، مش قبل ١١.","source":"من كلامك","at":${now - 26 * 3_600_000}},
              {"id":"mem-3","text":"بيشتغل على شورتس حكاية مكان أيام الأحد والثلاثاء.","source":"من المحادثة","at":${now - 50 * 3_600_000}}
            ]
            """.trimIndent()
        )
    }

    @Test
    fun theMemoryPage() {
        seedMemory()
        // The connected state, for the picture: a folder already chosen in his Drive.
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("nora_drive", android.content.Context.MODE_PRIVATE)
            .edit()
            .putString("tree", "content://com.google.android.apps.docs.storage/tree/primary%3ANora")
            .putLong("synced_at", System.currentTimeMillis() - 120_000)
            .apply()
        // And the server copy, written a little before that: the line above the folder.
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("nora_cloud", android.content.Context.MODE_PRIVATE)
            .edit()
            .putLong("saved_at", System.currentTimeMillis() - 180_000)
            .apply()
        HarnessHooks.renderMemoryOpen = true
        shoot("04_memory")
        reset()
    }

    /** Three reminders the way the store holds them, written plain: no keystore here. */
    private fun seedReminders() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "nora").apply { mkdirs() }
        val now = System.currentTimeMillis()
        File(dir, "reminders.json").writeText(
            """
            [
              {"id":"rem-1","text":"كلّم المورّد عن الفاتورة","at":${now + 3_600_000},"done":false,"createdAt":${now}},
              {"id":"rem-2","text":"اجتماع الفريق الساعة ١١","at":${now + 86_400_000},"done":false,"createdAt":${now}},
              {"id":"rem-3","text":"ابعث الشورت النهاردة","at":${now - 7_200_000},"done":true,"createdAt":${now - 90_000_000}}
            ]
            """.trimIndent()
        )
    }

    @Test
    fun theRemindersPage() {
        seedReminders()
        HarnessHooks.renderRemindersOpen = true
        shoot("14_reminders")
        reset()
    }

    @Test
    fun theConnectionsPage() {
        HarnessHooks.renderConnectionsOpen = true
        shoot("05_connections")
        reset()
    }

    @Test
    fun theVaultButtonInABubble() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "chat").apply { mkdirs() }
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "seed-vault-1",
                    text = BiText(
                        "هاي صفحة آمنة لـ Notion. اضغط الزر واكتب كلمة السر مرة وحدة، وأنا بكمّل تسجيل الدخول.\nhttps://nora-ai.noraassistant90.workers.dev/vault/request/abc123",
                        "Here is a secure page for Notion. Press the button and type the password once, and I will finish the sign-in.\nhttps://nora-ai.noraassistant90.workers.dev/vault/request/abc123"
                    ),
                    isFromNora = true,
                    timeLabel = BiText("٩:٣٠ م", "9:30 PM"),
                    sentAt = System.currentTimeMillis() - 90_000L,
                    seq = 1L,
                    actionLabel = BiText("افتح الصفحة الآمنة", "Open the secure page"),
                    actionUrl = "https://nora-ai.noraassistant90.workers.dev/vault/request/abc123"
                )
            )
        )
        shoot("31_vault_button")
        reset()
    }

    @Test
    fun theLongMessageBubble() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "chat").apply { mkdirs() }
        val long = "هاي رسالة طويلة عشان أشوف إذا الفقاعة بتكبر مع الكلام ولا الكلام بيطلع برّاها. " +
            "لازم الكلام يلتف جوا الفقاعة، وكل سطر يضل جوا الحواف، والفقاعة تاخد ارتفاعها من كلامها مش من شي تاني. " +
            "وزيادة كمان شوي كلام عشان نتأكد إن السطر الأخير ما بينقص.\n" +
            "https://nora-ai.noraassistant90.workers.dev/vault/request/0123456789abcdef0123456789abcdef"
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "seed-long-1",
                    text = BiText(long, long),
                    isFromNora = true,
                    timeLabel = BiText("٩:٣٠ م", "9:30 PM"),
                    sentAt = System.currentTimeMillis() - 90_000L,
                    seq = 1L
                )
            )
        )
        shoot("32_long_bubble")
        reset()
    }

    @Test
    fun theLongMessageWithAButton() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "chat").apply { mkdirs() }
        val long = "هاي رسالة طويلة مع زر جواها. الفقاعة لازم تكبر مع الكلام والزر يضل جوا عرضها، " +
            "والرابط الطويل يلتف على أكتر من سطر بدل ما يطلع برّا الحواف.\n" +
            "https://nora-ai.noraassistant90.workers.dev/vault/request/0123456789abcdef0123456789abcdef"
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "seed-long-2",
                    text = BiText(long, long),
                    isFromNora = true,
                    timeLabel = BiText("٩:٣٠ م", "9:30 PM"),
                    sentAt = System.currentTimeMillis() - 90_000L,
                    seq = 1L,
                    actionLabel = BiText("افتح الصفحة الآمنة", "Open the secure page"),
                    actionUrl = "https://nora-ai.noraassistant90.workers.dev/vault/request/0123456789abcdef0123456789abcdef"
                )
            )
        )
        shoot("33_long_bubble_button")
        reset()
    }

    @Test
    fun theLongMessageFromHim() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "chat").apply { mkdirs() }
        val long = "هاي رسالة طويلة مني أنا، عشان أشوف إذا فقاعتي بتكبر مع الكلام ولا الكلام بيطلع برّاها. " +
            "لازم كل سطر يضل جوا الحواف، والفقاعة تاخد عرضها من كلامها.\n" +
            "https://nora-ai.noraassistant90.workers.dev/vault/request/0123456789abcdef0123456789abcdef"
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "seed-long-3",
                    text = BiText(long, long),
                    isFromNora = false,
                    timeLabel = BiText("٩:٣٠ م", "9:30 PM"),
                    sentAt = System.currentTimeMillis() - 90_000L,
                    seq = 1L
                )
            )
        )
        shoot("34_long_from_him")
        reset()
    }

    @Test
    fun theSecurityPage() {
        HarnessHooks.renderSecurityOpen = true
        shoot("30_security")
        reset()
    }

    @Test
    fun theSettingsSheet() {
        HarnessHooks.renderSettingsOpen = true
        shoot("06_settings")
        reset()
    }

    @Test
    fun theTopicsPage() {
        HarnessHooks.renderTopicsOpen = true
        shoot("07_topics")
        reset()
    }

    @Test
    fun theChatUnderTheHeader() {
        seedLongThread()
        shoot("09_chat_scrolled")
        reset()
    }

    @Test
    fun theVoiceNoteMenu() {
        seedWithMedia()
        HarnessHooks.renderBubbleMenuFor = "m2"
        shoot("19_voice_menu")
        reset()
    }

    @Test
    fun theMediaLibrary() {
        seedWithMedia()
        HarnessHooks.renderMediaThumbs = true
        HarnessHooks.renderMediaOpen = true
        shoot("08_media")
        reset()
    }

    /** Nora hands him a Word file and a PDF, made on the phone. */
    private fun seedWithDocuments() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "chat").apply { mkdirs() }
        val media = File(app.filesDir, "chat/media").apply { mkdirs() }
        val plan = com.manzouma.app.docs.DocWriter.writeDocx(
            "خطة الأسبوع\nالمكالمة مع المورد يوم الاثنين الساعة الحادية عشرة.",
            File(media, "خطة-الأسبوع.docx"),
            title = "خطة الأسبوع"
        )
        val report = com.manzouma.app.docs.DocWriter.writePdf(
            "تقرير قصير\nأراجع الفاتورة قبل الاجتماع.",
            File(media, "تقرير-قصير.pdf"),
            title = "تقرير قصير"
        )
        val now = System.currentTimeMillis()
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "d1",
                    text = BiText("اكتبلي خطة الأسبوع في ملف وورد", "Write this week's plan as a Word file"),
                    isFromNora = false,
                    timeLabel = BiText("٩:٤٠ ص", "9:40"),
                    seq = 1,
                    sentAt = now - 600_000
                ),
                ChatMessage(
                    id = "d2",
                    text = BiText("هيدا الملف.", "Here is the file."),
                    isFromNora = true,
                    timeLabel = BiText("٩:٤٠ ص", "9:40"),
                    attachment = ChatAttachment(
                        ChatAttachmentKind.FILE,
                        plan.absolutePath,
                        plan.name
                    ),
                    seq = 2,
                    sentAt = now - 590_000
                ),
                ChatMessage(
                    id = "d3",
                    text = BiText("والتقرير كـ PDF", "And the report as a PDF"),
                    isFromNora = false,
                    timeLabel = BiText("٩:٤١ ص", "9:41"),
                    seq = 3,
                    sentAt = now - 580_000
                ),
                ChatMessage(
                    id = "d4",
                    text = BiText("هيدا الملف.", "Here is the file."),
                    isFromNora = true,
                    timeLabel = BiText("٩:٤١ ص", "9:41"),
                    attachment = ChatAttachment(
                        ChatAttachmentKind.FILE,
                        report.absolutePath,
                        report.name
                    ),
                    seq = 4,
                    sentAt = now - 570_000
                )
            )
        )
    }

    @Test
    fun theDocumentThread() {
        seedWithDocuments()
        shoot("10_docs")
        reset()
    }

    /**
     * The four cases his bubble report named, one shot each: a single short word, a message
     * with a file attached, and a long voice-note reply. The long paragraph is
     * [theLongMessageBubble] above. Every one of them is the same rectangle now, and the text
     * has to sit inside it in all four.
     */
    @Test
    fun aSingleShortWord() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "chat").apply { mkdirs() }
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "seed-short-1",
                    text = BiText("تمام", "Okay"),
                    isFromNora = true,
                    timeLabel = BiText("٩:٣٠ م", "9:30 PM"),
                    sentAt = System.currentTimeMillis() - 90_000L,
                    seq = 1L
                )
            )
        )
        shoot("40_short_word")
        reset()
    }

    @Test
    fun aMessageWithAFile() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "chat").apply { mkdirs() }
        val report = File(dir, "تقرير-المنظومة.pdf").apply { writeBytes(ByteArray(48 * 1024)) }
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "seed-file-1",
                    text = BiText("هيدا التقرير.", "Here is the report."),
                    isFromNora = true,
                    timeLabel = BiText("٩:٣١ م", "9:31 PM"),
                    attachment = ChatAttachment(ChatAttachmentKind.FILE, report.absolutePath, report.name),
                    sentAt = System.currentTimeMillis() - 60_000L,
                    seq = 1L
                )
            )
        )
        shoot("41_with_file")
        reset()
    }

    @Test
    fun aLongVoiceNoteReply() {
        val dir = File(RuntimeEnvironment.getApplication().filesDir, "chat").apply { mkdirs() }
        val note = File(dir, "nora-voice-shot.wav").apply { writeBytes(ByteArray(96 * 1024)) }
        seedStore(
            dir,
            listOf(
                ChatMessage(
                    id = "seed-voice-1",
                    text = BiText("هيدي رسالة صوتية.", "Here is a voice note."),
                    isFromNora = true,
                    timeLabel = BiText("٩:٣٢ م", "9:32 PM"),
                    attachment = ChatAttachment(ChatAttachmentKind.VOICE, note.absolutePath, note.name, 42_000L),
                    sentAt = System.currentTimeMillis() - 30_000L,
                    seq = 1L
                )
            )
        )
        shoot("42_long_voice")
        reset()
    }
}
