package com.manzouma.app.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.manzouma.app.chat.MediaTools
import com.manzouma.app.chat.NoraBrain
import com.manzouma.app.chat.RecordLookup
import com.manzouma.app.data.AppConfig
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatAttachment
import com.manzouma.app.data.ChatAttachmentKind
import com.manzouma.app.data.ChatMessage
import androidx.core.content.ContextCompat
import com.manzouma.app.data.AccountLink
import com.manzouma.app.data.RemoteNode
import com.manzouma.app.data.VaultClient
import com.manzouma.app.data.VaultStore
import com.manzouma.app.ui.screens.PermissionRow
import com.manzouma.app.data.ChatStore
import com.manzouma.app.data.ConnectorCatalog
import com.manzouma.app.data.DeviceData
import com.manzouma.app.data.DeviceReaders
import com.manzouma.app.data.ImageAsks
import com.manzouma.app.data.ImageEdit
import com.manzouma.app.data.ImageOps
import com.manzouma.app.data.DriveMirror
import com.manzouma.app.data.MediaJobs
import com.manzouma.app.data.MemoryCloud
import com.manzouma.app.data.MemoryFact
import com.manzouma.app.data.MemoryKeeper
import com.manzouma.app.data.MemoryStore
import com.manzouma.app.data.PersonaStore
import com.manzouma.app.data.ProjectGuide
import com.manzouma.app.data.ProjectIdentity
import com.manzouma.app.data.BuildHistory
import com.manzouma.app.data.ProjectStore
import com.manzouma.app.data.ReminderStore
import com.manzouma.app.data.RepairLoop
import com.manzouma.app.data.MemoryRules
import com.manzouma.app.data.SendFailure
import com.manzouma.app.data.RepairSearch
import com.manzouma.app.data.Reminders
import com.manzouma.app.data.ScreenAsks
import com.manzouma.app.data.SiteStore
import com.manzouma.app.docs.SheetWriter
import com.manzouma.app.data.SeedRepository
import com.manzouma.app.data.ToolAdder
import com.manzouma.app.data.ToolAct
import com.manzouma.app.data.ToolActs
import com.manzouma.app.data.ToolCalls
import com.manzouma.app.data.RenderTools
import com.manzouma.app.data.CommandTools
import com.manzouma.app.data.GitHubRepos
import com.manzouma.app.data.ToolProposal
import com.manzouma.app.data.VideoBrief
import com.manzouma.app.data.Chain
import com.manzouma.app.data.ToolAsks
import com.manzouma.app.data.ToolRegistry
import com.manzouma.app.data.VoiceAsks
import com.manzouma.app.data.PlanDoc
import com.manzouma.app.data.AccountSetup
import com.manzouma.app.data.YouTubeUpload
import com.manzouma.app.data.ChannelStudy
import com.manzouma.app.data.ImageText
import com.manzouma.app.voice.LiveTalk
import com.manzouma.app.voice.PhoneEars
import com.manzouma.app.data.PhoneOcr
import com.manzouma.app.data.ProjectReview
import com.manzouma.app.data.PlanTools
import com.manzouma.app.data.Registry
import com.manzouma.app.data.RegistryTools
import com.manzouma.app.data.DecisionQueue
import com.manzouma.app.data.DecisionTools
import com.manzouma.app.data.TopicContext
import com.manzouma.app.data.chatTimeLabel
import com.manzouma.app.net.MediaApi
import com.manzouma.app.net.UrlCheck
import com.manzouma.app.docs.DocWriter
import com.manzouma.app.voice.NoraVoice
import com.manzouma.app.ui.screens.ChatActions
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

/**
 * The whole model of the standalone chat: the thread on disk, a send, and her answer.
 *
 * Every message is written the moment it is made, so closing the app loses nothing. The
 * thread it sends to the model is the open topic's last few lines, never the whole
 * conversation, and the deep-thinking switch is read from the phone at send time.
 */
class ChatHost(private val scope: CoroutineScope, context: Context) {

    private val appContext = context.applicationContext
    private val store = ChatStore(File(appContext.filesDir, "chat"))
    private val personaStore = PersonaStore(appContext)

    // Where a result file lands: inside the chat's own folder, so it is a message like any other.
    private val mediaFolder = File(appContext.filesDir, "chat/media")
    private val mediaJobs = MediaJobs(scope, mediaFolder)
    private val voice = NoraVoice(appContext, scope)

    /** The live conversation, once he starts one: the ears stay open between turns. */
    private var liveTalk: LiveTalk? = null
    private var lastSpokenText: String = ""
    private var lastSpokenAtMs: Long = 0L
    private var livePlayer: android.media.MediaPlayer? = null

    /** Whether her answer comes back as speech as well as text. He changes it by saying so. */
    private var liveVoice = true

    // What she remembers, and the Drive folder the same memory is copied into.
    private val memoryStore = MemoryStore(appContext)
    // The project she writes for him: files on the phone, zipped when it is time to build.
    private val projectStore = ProjectStore(appContext)
    // The site she writes: files on the phone, a picture of the page, and his word to publish.
    private val siteStore = SiteStore(appContext)
    // Who the project is, so a build replaces the app on his phone instead of replacing his data.
    private val identity = ProjectIdentity(appContext)
    // The source of every build, so «رجّعني للقديم» has something to go back to.
    private val builds = BuildHistory(appContext)
    private val toolRegistry = ToolRegistry(appContext)
    private var memoryFacts by mutableStateOf(memoryStore.all())
    private var driveFolder by mutableStateOf(DriveMirror.folderName(appContext))
    private var driveSyncedAt by mutableStateOf(DriveMirror.syncedAt(appContext))
    // The copy on the server, and whether this phone is allowed to write over it yet.
    private var cloudSavedAt by mutableStateOf(MemoryCloud.savedAt(appContext))
    private var memorySynced by mutableStateOf(false)
    // The page she asked to open, read once by the page itself and then cleared.
    private var openPage by mutableStateOf<String?>(null)
    // The tool he asked about, waiting for his one word before anything is fetched.
    private var pendingProposal: ToolProposal.Found? = null
    // A permission the phone is missing: raised once, asked by the screen, then cleared.
    private var permissionAsk by mutableStateOf<String?>(null)
    // The vault: a password he chooses, a key derived from it, ciphertext at rest.
    private val vault = VaultStore(appContext)
    // His own machine, when he has one: an address, a key, and one honest test.
    private val node = RemoteNode(appContext)
    private var nodeKey = ""
    private var nodeSaid by mutableStateOf<String?>(null)

    // The reminders she set, and the phone's alarm clock holding them.
    private val reminderStore = ReminderStore(appContext)

    // The routines she has learned, on the phone. Written from real use, never pre-filled.
    private val skillStore = com.manzouma.app.data.SkillStore(appContext)

    // The facts he was shown to choose between, when one deletion could mean more than one.
    private var deleteCandidates by mutableStateOf<List<MemoryFact>>(emptyList())

    var language by mutableStateOf(AppLanguage.AR)
        private set

    private val messages = mutableStateListOf<ChatMessage>().apply {
        val saved = store.load()
        if (saved.isEmpty()) {
            addAll(SeedRepository.initialChatMessages)
            store.saveAll(toList())
        } else {
            addAll(saved)
        }
    }

    // Every message still waiting for its answer, not just the newest one: two sends in a row
    // are two separate asks, and the first must keep its own spinner and its own stage line.
    private val messageIds = com.manzouma.app.data.MessageIds()

    private var sendingIds by mutableStateOf<Set<String>>(emptySet())
    private var failedIds by mutableStateOf<Set<String>>(emptySet())
    private var failedReasons by mutableStateOf<Map<String, String>>(emptyMap())
    private var sendingStage by mutableStateOf<Map<String, String>>(emptyMap())

    private var deepOn by mutableStateOf(personaStore.deepOn)
    private var deepRemaining by mutableStateOf(remainingToday())

    init {
        RenderTools.attachVault(vault, mediaFolder)
        CommandTools.attachVault(vault)
        GitHubRepos.attachVault(vault)
        // A new day: yesterday's count is not today's answer, so the menu shows nothing
        // until the server says what today has left.
        if (personaStore.deepDay != today()) {
            personaStore.deepDay = today()
            personaStore.deepRemaining = null
            deepRemaining = null
        }
        restoreFromDrive()
        syncTools()
        // The voice engine is loaded at open, not at the first spoken answer: the copy out of
        // the bundle and the three ONNX sessions take long enough that the first reply looked
        // silent.
        scope.launch {
            runCatching { voice.warmUp() }.onFailure {
                com.manzouma.app.voice.VoiceLog.note(appContext, "warmUp: " + (it.message ?: it.toString()))
            }
        }
        // Whatever was waiting for him while the phone was locked, broken or offline is here the
        // moment the app opens: the queue is the app's own and nothing expires.
        DecisionQueue.attach(appContext)
        DecisionTools.attach(appContext)
        // The registries are mirrored both ways at start-up: the phone's copy goes up so a task
        // can use it with the phone off, and anything the worker added comes down.
        Registry.attach(appContext)
        RegistryTools.attach(appContext)
        // The plan documents are the task's own record: written before the work and updated
        // after every step, so a restart resumes at the right step instead of starting over.
        PlanDoc.attach(appContext)
        // The plan's PDF is delivered the way any other result is: a file in the thread.
        com.manzouma.app.data.PlanTools.attach(appContext)
        com.manzouma.app.data.PlanTools.onPdf = { file, caption ->
            addToolFile(BiText(caption, caption), file, null)
        }
        scope.launch {
            Registry.pull()
            Registry.mirror()
        }
        val waiting = DecisionQueue.pending()
        if (waiting.isNotEmpty()) {
            val lines = DecisionQueue.lines()
            addNora(BiText(lines.joinToString("\n"), lines.joinToString("\n")), null, null)
        }
        // A restart is not a reason to lose a reminder: every one still to come is set again.
        Reminders.rescheduleAll(appContext, reminderStore)
    }

    /**
     * The Drive copy is the one that survives a lost phone: when this phone has nothing, the
     * file in the chosen folder is read back in; either way the folder is brought up to date
     * with what the phone knows now.
     */
    private fun restoreFromDrive() {
        if (memoryFacts.isEmpty()) {
            DriveMirror.read(appContext)?.let { json ->
                if (memoryStore.mergeFrom(json) > 0) memoryFacts = memoryStore.all()
            }
        }
        if (memoryFacts.isNotEmpty()) {
            // This phone has her memory: it is the copy the server is brought up to date with.
            memorySynced = true
        } else {
            // A new phone, or a reinstall: the server's copy comes down before anything goes
            // up. A phone that wrote first would wipe the copy it came to fetch.
            scope.launch {
                MemoryCloud.load()
                    .onSuccess { json ->
                        if (json != null && memoryStore.mergeFrom(json) > 0) {
                            memoryFacts = memoryStore.all()
                        }
                        memorySynced = true
                        mirror()
                    }
                    .onFailure { memorySynced = false }
            }
        }
        mirror()
    }

    /** Writes the memory out after every change. The phone's copy is the live one. */
    private fun mirror() {
        if (DriveMirror.tree(appContext) != null &&
            DriveMirror.write(appContext, memoryStore.toJson())
        ) {
            driveSyncedAt = DriveMirror.syncedAt(appContext)
        }
        pushMemory()
    }

    /**
     * The copy on the server: the whole memory, after every change.
     *
     * It waits for the restore above. A phone that could not read the copy is not allowed to
     * write over it, so a failed read means this session keeps its changes on the phone.
     */
    private fun pushMemory() {
        if (!memorySynced || !AppConfig.isConfigured) return
        val json = memoryStore.toJson()
        scope.launch {
            MemoryCloud.save(appContext, json)?.let { at -> cloudSavedAt = at }
        }
    }

    fun slice(): ChatSlice = ChatSlice(
        language = language,
        chatMessages = messages.toList(),
        failedCloudIds = failedIds,
        failedReasons = failedReasons,
        sendingStage = sendingStage,
        sendingIds = this.sendingIds,
        persona = personaStore.persona,
        deepOn = deepOn,
        deepRemaining = deepRemaining,
        memoryFacts = memoryFacts,
        tools = toolRegistry.all(),
        reminders = reminderStore.all(),
        driveFolder = driveFolder,
        driveSyncedAt = driveSyncedAt,
        cloudSavedAt = cloudSavedAt,
        cloudSynced = memorySynced,
        openPage = openPage,
        permissionAsk = permissionAsk,
        connectedAccounts = ConnectorCatalog.ALL.map { it.id }
            .filter { AccountLink.connected(appContext, ConnectorCatalog.signInOf(it)) }
            .toSet(),
        grantedServices = ConnectorCatalog.ALL.map { it.id }
            .filter { it in AccountLink.granted(appContext, ConnectorCatalog.signInOf(it)) }
            .toSet(),
        blockedAccounts = ConnectorCatalog.ALL.mapNotNull { connector ->
            val reason = AccountLink.blocked(appContext, ConnectorCatalog.signInOf(connector.id))
            if (reason.isBlank()) null else connector.id to reason
        }.toMap(),
        permissions = permissionRows(),
        vaultHasMaster = vault.hasMaster,
        vaultOpen = vault.isOpen,
        nodeAddress = node.address,
        nodeHasKey = node.hasToken,
        nodeSaid = nodeSaid
    )

    /** The three permissions the tools actually need, each read from the phone itself. */
    private fun permissionRows(): List<PermissionRow> {
        fun has(permission: String): Boolean =
            ContextCompat.checkSelfPermission(appContext, permission) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        return listOf(
            PermissionRow(
                id = "contacts",
                title = BiText("جهات الاتصال", "Contacts").get(language),
                line = BiText(
                    "عشان أدوّر باسم أو رقم وأنا على التلفون",
                    "So I can look someone up by name or number, on the phone"
                ).get(language),
                granted = DeviceReaders.has(appContext, "contacts")
            ),
            PermissionRow(
                id = "calendar",
                title = BiText("التقويم", "Calendar").get(language),
                line = BiText(
                    "عشان أقول لك شو عندك اليوم",
                    "So I can tell you what you have today"
                ).get(language),
                granted = DeviceReaders.has(appContext, "calendar")
            ),
            PermissionRow(
                id = "notifications",
                title = BiText("الإشعارات", "Notifications").get(language),
                line = BiText(
                    "عشان التذكير يوصلك في وقته",
                    "So a reminder reaches you on time"
                ).get(language),
                granted = has(android.Manifest.permission.POST_NOTIFICATIONS)
            )
        )
    }



    /** The screen has asked for the permission, so there is nothing left to raise. */
    fun permissionAsked() {
        permissionAsk = null
    }

    /**
     * «اربط»: the worker makes a sign-in link, he gets it in the thread, and the phone opens
     * it. The session stays with the worker; the phone keeps the account name and nothing else.
     */
    private fun connectAccount(id: String) {
        val connector = ConnectorCatalog.of(id) ?: return
        // A row with no usable open API connects in the app's own browser: he signs in once,
        // the profile keeps the session, and the app works the site for him after that. If the
        // site asks for a check or a captcha, the browser layer says which step needs him.
        if (connector.via == "browser") {
            val site = ConnectorCatalog.siteOf(id)
            scope.launch {
                addNora(
                    BiText(
                        "هفتح " + connector.title + " في متصفح التطبيق. سجّل دخولك مرة واحدة، والجلسة بتفضل محفوظة بعده. لو ظهر تحقق أو كابتشا، قولّي وأنا بستنى.",
                        "I am opening " + connector.title + " in the app's browser. Sign in once and the session stays saved after that. If a check or a captcha comes up, tell me and I wait."
                    ),
                    null,
                    null
                )
                val line = runCatching {
                    com.manzouma.app.data.InAppBrowser.of(appContext).open(site)
                }.getOrNull()
                addNora(
                    if (line.isNullOrBlank()) BiText(
                        "مقدرتش أفتح الموقع. جرّب تاني وأنا معاك.",
                        "I could not open the site. Try again and I am with you."
                    ) else BiText(line, line),
                    null,
                    null
                )
            }
            return
        }
        scope.launch {
            val link = AccountLink.link(connector.id)
            if (link == null) {
                addNora(AccountLink.noLink(connector.title), null, null)
                return@launch
            }
            addNora(AccountLink.asked(connector.title), null, null)
            addNora(BiText(link, link), null, null)
            runCatching {
                appContext.startActivity(
                    android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(link)
                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    private fun nextSeq(): Long = (messages.maxOfOrNull { it.seq } ?: 0L) + 1

    /**
     * An id for a new message that cannot collide with one made in the same millisecond.
     *
     * Two files from one job, or a note and its answer, are added back to back: the clock alone
     * gives them the same id, and then a delete, a retry or a reaction lands on the wrong one.
     */
    private fun newId(prefix: String): String = messageIds.next(prefix)

    /**
     * Everything the app holds about him, as records the answer is searched against: what she
     * remembers, and every line of every conversation - not only this topic's last few, so a
     * fact he gave her in one topic is found when he asks in another.
     */
    private fun recordsFor(): List<RecordLookup.Record> {
        val facts = memoryStore.all().map { RecordLookup.Record(it.text, "الذاكرة", it.at) }
        val said = messages.mapNotNull { message ->
            val line = message.text.ar.ifBlank { message.text.en }.trim()
            if (line.isBlank()) null
            else RecordLookup.Record(line, if (message.isFromNora) "كلام نورا" else "كلامه", message.sentAt)
        }
        return facts + said
    }

    private fun label(at: Long): BiText = BiText(
        chatTimeLabel(at, AppLanguage.AR, at),
        chatTimeLabel(at, AppLanguage.EN, at)
    )

    private fun today(): String {
        val now = Calendar.getInstance()
        return "${now.get(Calendar.YEAR)}-${now.get(Calendar.MONTH) + 1}-${now.get(Calendar.DAY_OF_MONTH)}"
    }

    private fun remainingToday(): Int? =
        if (personaStore.deepDay == today()) personaStore.deepRemaining else null

    private fun persist() = store.saveAll(messages.toList())

    /**
     * A file a tool produced, checked before it is offered.
     *
     * The rule for everything she says is done: look at the result first. A zero-byte file or
     * a picture that will not decode is a failure, not a result.
     */
    private fun addToolFile(caption: BiText, file: File, topicId: String?) {
        if (mediaJobs.usable(file)) {
            addNora(caption, file, topicId)
        } else {
            addNora(
                BiText(
                    "الملف اللي رجع مش سليم، فما عرضته عليك.",
                    "The file that came back is not usable, so I did not show it to you."
                ),
                null,
                topicId
            )
        }
    }

    /** Nora says a line and shows a file. A tool result reads like any other message. */
    private fun addNora(
        text: BiText,
        file: File?,
        topicId: String?,
        actionLabel: BiText? = null,
        actionUrl: String? = null
    ) {
        val now = System.currentTimeMillis()
        messages.add(
            ChatMessage(
                id = newId("nora-tool"),
                text = text,
                isFromNora = true,
                timeLabel = label(now),
                sentAt = now,
                seq = nextSeq(),
                topicId = topicId,
                actionLabel = actionLabel,
                actionUrl = actionUrl,
                attachment = file?.let {
                    ChatAttachment(
                        kind = when (it.extension.lowercase()) {
                            in setOf("mp4", "webm", "mov", "mkv") -> ChatAttachmentKind.VIDEO
                            in setOf("wav", "m4a", "mp3", "ogg", "aac") -> ChatAttachmentKind.VOICE
                            in setOf("pdf", "docx", "txt", "md", "csv") -> ChatAttachmentKind.FILE
                            else -> ChatAttachmentKind.IMAGE
                        },
                        path = it.absolutePath,
                        displayName = it.name
                    )
                }
            )
        )
        persist()
    }

    fun actions(onClose: () -> Unit): ChatActions = ChatActions(
        onClose = onClose,
        onConnectAccount = { id -> connectAccount(id) },
        onAllowPermission = { id -> permissionAsk = id },
        onVaultPattern = { pattern ->
            val made = if (!vault.hasMaster) vault.createWithPattern(pattern) else false
            val opened = when {
                made -> true
                vault.hasMaster -> vault.unlockWithPattern(pattern)
                else -> false
            }
            addNora(
                when {
                    made -> BiText(
                        "تم، صار في نمط للخزنة، وهي مفتوحة هلق.",
                        "Done, the vault has a pattern now, and it is open."
                    )
                    opened -> BiText("الخزنة مفتوحة.", "The vault is open.")
                    vault.hasMaster -> BiText(
                        "النمط غلط. جرّب تاني.",
                        "That pattern is wrong. Try again."
                    )
                    else -> BiText(
                        "النمط قصير. لازم أربع نقط على الأقل، وكل نقطة مرة وحدة.",
                        "That pattern is too short. It needs at least four dots, each one once."
                    )
                },
                null,
                null
            )
        },
        onNodeAddress = { value -> node.address = value },
        onNodeKey = { value ->
            // The machine's key belongs in the vault - that is where this page says it is kept.
            // With the vault locked it stays in memory for this session only, and it says so
            // instead of letting «المفتاح محفوظ» stand for something a restart will lose.
            nodeKey = value
            if (value.isNotBlank()) {
                if (vault.put(NODE_KEY_NAME, value)) {
                    node.hasToken = true
                } else {
                    nodeSaid = BiText(
                        "المفتاح في الذاكرة بس — افتح الخزنة فوق عشان ينحفظ ويبقى بعد ما تقفل التطبيق.",
                        "The key is in memory only — open the vault above so it is kept after the app closes."
                    ).get(language)
                }
            }
        },
        onNodeTest = {
            nodeSaid = null
            scope.launch {
                // The key typed in this session first, then the one the vault kept.
                val stored = vault.get(NODE_KEY_NAME).orEmpty()
                val key = nodeKey.ifBlank { stored }
                nodeSaid = if (key.isBlank() && node.hasToken) {
                    BiText(
                        "الخزنة مقفولة والمفتاح جوّاها. افتحها فوق وبعدين اختبر تاني.",
                        "The vault is locked and the key is inside it. Open it above, then test again."
                    ).get(language)
                } else {
                    node.check(node.address, key).said.get(language)
                }
            }
        },
        onOpenSecurity = { openPage = "security" },
        onSendMessage = { text, _ -> send(text, topicId = null) },
        // A voice note he recorded: it is a message like any other, and she hears it.
        onVoice = { file, ms -> addMine(BiText("", ""), file, ChatAttachmentKind.VOICE, ms, null) },
        // A file he picked: it is copied into the chat's own folder and sent.
        onAttach = { uri -> attachPicked(uri) },
        onSendAttachment = { text, attachment, topic -> sendStaged(text, attachment, topic) },
        onSendInTopic = { text, topic -> send(text, topicId = topic) },
        onClearChat = {
            messages.clear()
            store.clear()
        },
        onDeleteForMe = { id ->
            val index = messages.indexOfFirst { it.id == id }
            if (index >= 0) {
                val message = messages[index]
                messages[index] = message.copy(deletedForMe = true)
                persist()
                // A voice note's recording goes when the undo strip goes, not before: the five
                // seconds belong to him, and «تراجع» brings the note back whole.
                val attachment = message.attachment
                if (attachment != null && attachment.kind == ChatAttachmentKind.VOICE) {
                    scope.launch {
                        delay(UNDO_WINDOW_MS)
                        val now = messages.firstOrNull { it.id == id }
                        if (now == null || now.deletedForMe) {
                            runCatching { File(attachment.path).delete() }
                        }
                    }
                }
            }
        },
        onRestoreMessage = { message ->
            val index = messages.indexOfFirst { it.id == message.id }
            if (index >= 0) {
                messages[index] = message.copy(deletedForMe = false)
            } else {
                messages.add(message.copy(deletedForMe = false))
            }
            persist()
        },
        onForwardMessage = { message ->
            val now = System.currentTimeMillis()
            messages.add(
                message.copy(
                    id = newId(message.id + "-fwd"),
                    forwardedFrom = if (message.isFromNora) "نورا" else null,
                    sentAt = now,
                    timeLabel = label(now),
                    seq = nextSeq()
                )
            )
            persist()
        },
        onEditMessage = { id, newText ->
            val index = messages.indexOfFirst { it.id == id }
            if (index >= 0) {
                val old = messages[index]
                messages[index] = old.copy(
                    text = BiText(newText, newText),
                    edited = true,
                    editHistory = old.editHistory + old.text.ar
                )
                persist()
            }
        },
        onRetryCloud = { message -> ask(message) },
        onToggleDeep = { toggleDeep() },
        onDeleteMemory = { id ->
            if (memoryStore.remove(id)) {
                memoryFacts = memoryStore.all()
                mirror()
            }
        },
        onDriveFolderPicked = { uri ->
            DriveMirror.keep(appContext, uri)
            driveFolder = DriveMirror.folderName(appContext)
            restoreFromDrive()
        },
        onOpenDriveCopy = { DriveMirror.open(appContext) },
        onDeleteReminder = { id ->
            Reminders.cancel(appContext, id)
            reminderStore.remove(id)
        },
        onRemoveTool = { id -> toolRegistry.remove(id) },
        onPageOpened = { openPage = null }
    )

    /** His own message with a file on it: a voice note, a picture, a document. */
    private fun addMine(
        text: BiText,
        file: File,
        kind: ChatAttachmentKind,
        durationMs: Long,
        topicId: String?,
        andAsk: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        val message = ChatMessage(
            id = newId("mine"),
            text = text,
            isFromNora = false,
            timeLabel = label(now),
            sentAt = now,
            seq = nextSeq(),
            topicId = topicId,
            attachment = ChatAttachment(kind, file.absolutePath, file.name, durationMs)
        )
        messages.add(message)
        persist()
        if (andAsk) ask(message)
    }

    /** A file he picked from the phone: it moves into the chat's folder, then goes as a message. */
    private fun attachPicked(uri: android.net.Uri) {
        scope.launch {
            try {
                val name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "file"
                val target = File(mediaFolder, name)
                mediaFolder.mkdirs()
                // Through a part file: a copy that dies half way must not wear the real name.
                val part = File(target.parentFile, target.name + ".part")
                val copied = appContext.contentResolver.openInputStream(uri)?.use { input ->
                    part.outputStream().use { output -> input.copyTo(output) }
                } ?: 0L
                if (copied > 0L && !part.renameTo(target)) {
                    target.writeBytes(part.readBytes())
                }
                part.delete()
                // A picker can hand back a stream that opens and gives nothing: a file that
                // was moved, a permission that was only half granted. Sending an empty file as
                // his message would look like his own mistake, so it is said plainly instead.
                if (copied <= 0L) {
                    runCatching { target.delete() }
                    addNora(
                        BiText(
                            "الملف ده ما اتقرأش، فما بعتّه.",
                            "That file could not be read, so I did not send it."
                        ),
                        null,
                        null
                    )
                    return@launch
                }
                val kind = when (target.extension.lowercase()) {
                    in setOf("mp4", "webm", "mov", "mkv") -> ChatAttachmentKind.VIDEO
                    in setOf("wav", "m4a", "mp3", "ogg", "aac") -> ChatAttachmentKind.VOICE
                    in setOf("pdf", "docx", "txt", "md", "csv") -> ChatAttachmentKind.FILE
                    else -> ChatAttachmentKind.IMAGE
                }
                addMine(BiText("", ""), target, kind, 0L, null)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(BiText("ما قدرت أفتح الملف.", "I could not open that file."), null, null)
            }
        }
    }

    /** A library item he staged, with the words he wrote on it. */
    private fun sendStaged(text: String, attachment: ChatAttachment, topicId: String?) {
        val now = System.currentTimeMillis()
        val message = ChatMessage(
            id = newId("staged"),
            text = BiText(text, text),
            isFromNora = false,
            timeLabel = label(now),
            sentAt = now,
            seq = nextSeq(),
            topicId = topicId,
            attachment = attachment
        )
        messages.add(message)
        persist()
        ask(message)
    }

    private fun toggleDeep() {
        deepOn = !deepOn
        personaStore.deepOn = deepOn
    }

    private fun send(text: String, topicId: String?) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        val message = ChatMessage(
            id = newId("local"),
            text = BiText(trimmed, trimmed),
            isFromNora = false,
            timeLabel = label(now),
            sentAt = now,
            seq = nextSeq(),
            topicId = topicId
        )
        messages.add(message)
        persist()
        // He was shown a numbered list a moment ago: a number is the answer to it.
        val pick = trimmed.trim().toIntOrNull()
        if (deleteCandidates.isNotEmpty() && pick != null) {
            val chosen = deleteCandidates.getOrNull(pick - 1)
            deleteCandidates = emptyList()
            if (chosen != null) {
                removeFact(chosen, topicId)
            } else {
                addNora(BiText("ما في رقم كده.", "There is no such number."), null, topicId)
            }
            return
        }
        // «رابط نسخة الدريف»: the link to the copy, straight from Drive's own file id.
        if (asksForDriveLink(trimmed)) {
            addNora(
                if (DriveMirror.tree(appContext) == null) {
                    BiText("ما في فولدر دريف مختار بعد.", "No Drive folder is chosen yet.")
                } else {
                    BiText(
                        "النسخة محفوظة عندك على الدريف، بس الدريف ما بيعطيني رابط جاهز إلها.",
                        "The copy is in your Drive, but Drive gives me no ready link to it."
                    )
                },
                null,
                topicId
            )
            return
        }
        // «امسحي النسخة من الدريف»: the copy goes and the phone keeps its own memory.
        if (asksToDeleteDriveCopy(trimmed)) {
            val gone = DriveMirror.delete(appContext)
            if (gone) driveSyncedAt = null
            addNora(
                if (gone) {
                    BiText("تم مسح النسخة من الدريف", "The Drive copy is deleted")
                } else {
                    BiText("ما في نسخة على الدريف أمسحها", "There is no Drive copy to delete")
                },
                null,
                topicId
            )
            return
        }
        // «امسحي إن ...» / «امسحي دي»: a fact goes, and the phone answers on its own.
        MemoryKeeper.deletionIn(trimmed)?.let { ask ->
            forget(ask, topicId)
            return
        }
        // «غيّر لون الكوباية»: the last picture, changed on the worker and back in the chat.
        if (ImageAsks.asksForEdit(trimmed)) {
            editLastPicture(message, trimmed, topicId)
            return
        }
        // «حدّثي أدواتك»: the runner's own list comes in, so the registry is what the machine
        // really has and not what the app was built with.
        if (trimmed.contains("حدّثي أدواتك") || trimmed.contains("حدّثي الأدوات")) {
            syncTools(report = true, topicId = topicId)
            return
        }
        // «شو الأدوات اللي عندك؟»: the list, from the phone's own registry.
        if (ToolAsks.asksForList(trimmed)) {
            val tools = toolRegistry.all()
            val lines = ToolAsks.listLines(tools, language)
            addNora(
                if (tools.isEmpty()) {
                    BiText(lines, lines)
                } else {
                    BiText("هيدي أدواتي:\n\n$lines", "These are my tools:\n\n$lines")
                },
                null,
                topicId
            )
            return
        }
        // «نزّلي أداة <اسم أو رابط>»: look it up on GitHub, and propose — nothing is installed
        // until he says so, and an unclear licence never installs.
        ToolAsks.installTarget(trimmed)?.let { wanted ->
            proposeTool(wanted, topicId)
            return
        }
        val waiting = pendingProposal
        if (waiting != null && saysInstall(trimmed)) {
            pendingProposal = null
            installProposal(waiting, topicId)
            return
        }
        // «ضيفي أداة ...»: the manifest is drafted, called once, and only a real answer puts
        // it in the registry.
        ToolAsks.addTarget(trimmed)?.let { wanted ->
            addTool(wanted, topicId)
            return
        }
        // «شيلي أداة كذا»: removal is a sentence, like everything else.
        ToolAsks.removeTarget(trimmed)?.let { name ->
            val tool = ToolAsks.find(toolRegistry.all(), name)
            if (tool == null) {
                addNora(BiText("ما لقيت أداة بهالاسم.", "I have no tool by that name."), null, topicId)
            } else {
                toolRegistry.remove(tool.id)
                addNora(BiText("تم الحذف.", "Removed."), null, topicId)
            }
            return
        }
        // «حوّليها لنص» / «فرّغيلي الصوت»: the last voice note, transcribed by asking.
        if (VoiceAsks.asksForTranscription(trimmed)) {
            transcribeLastVoice(message, topicId)
            return
        }
        // «اقرأيلي النص ده» / «حوّلي النص ده لصوت»: her voice on words that are not a reply.
        VoiceAsks.readAloud(
            trimmed,
            messages.lastOrNull { !it.isFromNora && !it.deletedForMe }?.text?.ar
        )?.let { words ->
            speakText(words, topicId)
            return
        }
        // «افتحي الذاكرة» / «اقفلي»: a page he asked for opens, and nothing goes to the model.
        ScreenAsks.pageIn(trimmed)?.let { page ->
            openPage = page
            addNora(
                if (page == "close") BiText("قفلتها.", "Closed.") else BiText("فتحتها.", "Opened."),
                null,
                topicId
            )
            return
        }
        // «امسح الشغل القديم»: only his word, only what nothing depends on, and the rollback
        // target is kept and said out loud.
        if (asksToCleanOldBuilds(trimmed)) {
            cleanOldBuilds(topicId)
            return
        }
        // «رجّعني للقديم»: the previous build's source, rebuilt as a new version so Android
        // installs it over what he has — same behaviour as before, his data untouched.
        if (asksToRollBack(trimmed)) {
            rollBack(topicId)
            return
        }
        // «انشريه» / «شيلي الموقع» / «وريني الموقع»: the site's three words. Publishing is
        // only ever his sentence — there is no tool that can put a link live.
        if (asksToPublishSite(trimmed)) {
            publishSite(topicId)
            return
        }
        if (asksToUnpublishSite(trimmed)) {
            unpublishSite(topicId)
            return
        }
        if (asksForSitePreview(trimmed)) {
            previewSite(topicId)
            return
        }
        // «احفظي»: the fact stays on the phone and goes to Drive, and he gets the answer he
        // asked for — «تم الحفظ» — with no call to the model at all.
        MemoryKeeper.factIn(trimmed)?.let { fact ->
            saveFact(fact, "من كلامك", topicId)
            return
        }
        ask(message)
    }

    private val CLEAN_CUES = listOf(
        "امسح الشغل القديم", "امسحي الشغل القديم", "امسح النسخ القديمة", "امسحي النسخ القديمة",
        "امسح الريبوهات القديمة", "امسح الريبو القديم", "clean old builds", "delete old builds"
    )

    private fun asksToCleanOldBuilds(text: String): Boolean {
        val lowered = text.lowercase()
        return CLEAN_CUES.any { mentions(lowered, it) }
    }

    /**
     * «امسح الشغل القديم»: the old builds go, the two that matter stay.
     *
     * The current version and the one before it are kept — the second is what rollback rebuilds
     * from — and the newest source is copied into the Drive folder he chose, if he chose one.
     * Nothing is deleted unless he said so, and nothing is deleted before it is kept.
     */
    private fun cleanOldBuilds(topicId: String?) {
        val current = identity.of("app").versionCode
        val result = builds.clean("app", current)
        if (result.deleted.isEmpty()) {
            addNora(
                BiText("ما في نسخ قديمة أمسحها.", "There are no old builds to delete."),
                null,
                topicId
            )
            return
        }
        // One copy on Drive, the newest, before anything else is said to be cleaned.
        val newest = builds.previous("app", current + 1)
        val keptOnDrive = if (newest == null) {
            false
        } else {
            val zip = projectStore.zip(File(mediaFolder, "nora-latest-app.zip"))
            zip != null && DriveMirror.writeFile(
                appContext,
                "nora-latest-app.zip",
                zip.readBytes()
            )
        }
        val keptLine = result.kept.joinToString("، ")
        addNora(
            BiText(
                "مسحت " + result.deleted.size + " نسخة قديمة. خليت " + keptLine +
                    " — وحدة منهم محفوظة عشان «رجّعني للقديم» تلاقي عليها." +
                    if (keptOnDrive) " ونسخت آخر شغل على الدريف." else " وما في فولدر دريف مختار، فما نسخت عليه.",
                "Deleted " + result.deleted.size + " old builds. Kept " + keptLine +
                    " — one of them is kept so a rollback has somewhere to go." +
                    if (keptOnDrive) " And copied the newest to Drive." else " No Drive folder is chosen, so nothing was copied there."
            ),
            null,
            topicId
        )
    }

    private val INSTALL_YES = listOf("نزّلها", "نزلّها", "ثبّتها", "ثبتها", "نزّليها", "install it", "install")

    private fun saysInstall(text: String): Boolean {
        val lowered = text.trim().lowercase()
        return INSTALL_YES.any { mentions(lowered, it) }
    }

    /** Look it up on GitHub and say what it is. Nothing is fetched, nothing is installed. */
    private fun proposeTool(wanted: String, topicId: String?) {
        val repo = ToolProposal.repoOf(wanted)
        if (repo == null) {
            addNora(
                BiText(
                    "عطيني اسم الريبو بصيغة صاحب/اسم، أو رابط GitHub.",
                    "Give me the repository as owner/name, or a GitHub link."
                ),
                null,
                topicId
            )
            return
        }
        addNora(BiText("عم دوّر عليها: " + repo, "Looking it up: " + repo), null, topicId)
        scope.launch {
            val found = ToolProposal.lookUp(repo)
            if (found == null) {
                addNora(
                    BiText(
                        "ما لقيت ريبو بهالاسم على GitHub، فما في شي ينزل.",
                        "I found no repository by that name on GitHub, so there is nothing to install."
                    ),
                    null,
                    topicId
                )
                return@launch
            }
            pendingProposal = found
            addNora(ToolProposal.describe(found), null, topicId)
        }
    }

    /** His word: the machine fetches the pinned commit, installs it, runs it once. */
    private fun installProposal(found: ToolProposal.Found, topicId: String?) {
        scope.launch {
            val outcome = ToolAdder.installFromGitHub(
                registry = toolRegistry,
                found = found,
                saidYes = true,
                commit = found.pushedAt
            ) { commit ->
                // The machine does the install; this is the one call that asks it to.
                val body = JSONObject().apply {
                    put("tool", "tool_install")
                    put("repo", found.repo)
                    put("commit", commit)
                    put("licence", found.licence)
                }
                val job = MediaApi.start("tool_install", body, listOf())
                var latest = job
                var tries = 0
                while (tries < 60) {
                    delay(10_000)
                    tries++
                    runCatching { MediaApi.status(job.id) }.onSuccess { latest = it }
                    when (latest.status) {
                        "done" -> return@installFromGitHub "installed " + found.repo
                        "failed" -> return@installFromGitHub latest.error ?: "error"
                    }
                }
                "error: timed out"
            }
            addNora(outcome.said, null, topicId)
            if (outcome.installed) syncTools(report = false, topicId = topicId)
        }
    }

    private val ROLLBACK_CUES = listOf("رجّعني للقديم", "رجعني للقديم", "رجّع النسخة القديمة", "roll back", "rollback")

    private fun asksToRollBack(text: String): Boolean {
        val lowered = text.lowercase()
        return ROLLBACK_CUES.any { mentions(lowered, it) }
    }

    /**
     * The previous build, rebuilt as a new version.
     *
     * Not a downgrade — Android refuses those — but the old source with a higher versionCode,
     * which installs over what he has and leaves his data alone.
     */
    private fun rollBack(topicId: String?) {
        val current = identity.of("app")
        val previous = builds.previous("app", current.versionCode)
        if (previous == null) {
            addNora(
                BiText(
                    "ما في نسخة قديمة محفوظة أرجعلك عليها.",
                    "There is no earlier build saved to go back to."
                ),
                null,
                topicId
            )
            return
        }
        val restored = builds.restore(previous, projectStore)
        if (restored == 0) {
            addNora(
                BiText("ما قدرت أرجّع الملفات.", "I could not put the files back."),
                null,
                topicId
            )
            return
        }
        val zip = projectStore.zip(File(mediaFolder, "project-rollback-" + System.currentTimeMillis() + ".zip"))
        if (zip == null) {
            addNora(BiText("المشروع فضي.", "The project is empty."), null, topicId)
            return
        }
        val who = identity.nextVersion("app")
        val params = JSONObject().apply {
            put("package", who.packageName)
            put("version_code", who.versionCode)
            put("key_id", who.keyId)
        }
        addNora(
            BiText(
                "رجّعت كود النسخة " + previous.versionCode + "، وببنيه كنسخة " + who.versionCode +
                    " عشان ينزل فوق اللي عندك وبياناتك تبقى.",
                "Put back the code of version " + previous.versionCode + ", building it as version " +
                    who.versionCode + " so it installs over yours and keeps your data."
            ),
            null,
            topicId
        )
        startBuildLoop(zip, params, topicId)
    }

    private val PUBLISH_CUES = listOf("انشريه", "انشري الموقع", "انشر الموقع", "انشريلي الموقع", "publish it", "publish the site")
    private val UNPUBLISH_CUES = listOf("شيلي الموقع", "امسحي الموقع", "وقفي الموقع", "unpublish")
    private val PREVIEW_CUES = listOf("وريني الموقع", "معاينة الموقع", "شكله كيف", "preview the site")

    /** «انشريه»: the one word that puts a link live. Nothing else does. */
    private fun asksToPublishSite(text: String): Boolean {
        val lowered = text.lowercase()
        return PUBLISH_CUES.any { mentions(lowered, it) }
    }

    private fun asksToUnpublishSite(text: String): Boolean {
        val lowered = text.lowercase()
        return UNPUBLISH_CUES.any { mentions(lowered, it) }
    }

    private fun asksForSitePreview(text: String): Boolean {
        val lowered = text.lowercase()
        return PREVIEW_CUES.any { mentions(lowered, it) }
    }

    /**
     * The preview: the site's own files, rendered off the phone at a phone's size.
     *
     * No publish, no link, no public address — the page is drawn from the zip in hand, so a
     * preview can never make something live.
     */
    private fun previewSite(topicId: String?) {
        if (!siteStore.hasPage()) {
            addNora(
                BiText(
                    "ما في index.html لسه، فما في صفحة أصوّرها.",
                    "There is no index.html yet, so there is no page to render."
                ),
                null,
                topicId
            )
            return
        }
        val server = siteStore.serverFiles()
        if (server.isNotEmpty()) {
            addNora(refuseServerFiles(server), null, topicId)
            return
        }
        scope.launch {
            val zip = siteStore.zip(File(mediaFolder, "site-preview-" + System.currentTimeMillis() + ".zip"))
            if (zip == null) {
                addNora(BiText("الموقع فضي.", "The site is empty."), null, topicId)
                return@launch
            }
            try {
                val blob = MediaApi.upload(zip)
                val job = MediaApi.start("site_preview", JSONObject(), listOf(blob))
                mediaJobs.watch(
                    job = job,
                    onDone = { file, done ->
                        addToolFile(mediaJobs.caption(done.tool), file, topicId)
                    },
                    onFailed = { why -> addNora(BiText(why, why), null, topicId) }
                )
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(
                    BiText("ما قدرت أوصل للمشغّل.", "I could not reach the machine."),
                    null,
                    topicId
                )
            }
        }
    }

    /** «انشريه»: the site goes live, and the link lands in the thread. */
    private fun publishSite(topicId: String?) {
        val server = siteStore.serverFiles()
        if (server.isNotEmpty()) {
            addNora(refuseServerFiles(server), null, topicId)
            return
        }
        if (!siteStore.hasPage()) {
            addNora(
                BiText(
                    "ما في index.html، فما في صفحة تنشر.",
                    "There is no index.html, so there is nothing to publish."
                ),
                null,
                topicId
            )
            return
        }
        val slug = siteStore.slug.ifBlank { siteStore.slugFor(siteTitle()) }
        siteStore.slug = slug
        scope.launch {
            val zip = siteStore.zip(File(mediaFolder, "site-" + slug + ".zip"))
            if (zip == null) {
                addNora(BiText("الموقع فضي.", "The site is empty."), null, topicId)
                return@launch
            }
            try {
                val url = MediaApi.publishSite(slug, zip)
                // "Live" is a claim about the address, so the address is fetched: a page that
                // does not answer is not published, whatever the server replied.
                val needle = siteTitle().ifBlank { "<html" }
                val live = UrlCheck.reads(url, needle)
                addNora(
                    if (live) {
                        BiText("الموقع صار لايف، وجرّبت الرابط:\n" + url, "The site is live, and I checked the link:\n" + url)
                    } else {
                        BiText(
                            "رفعت الموقع بس الرابط ما رجّع الصفحة. جرّب تاني أو قوللي.",
                            "I uploaded the site but the link did not come back with the page. Try again, or tell me."
                        )
                    },
                    null,
                    topicId
                )
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(
                    BiText(
                        "ما قدرت أنشر الموقع. جرّب تاني.",
                        "I could not publish the site. Try again."
                    ),
                    null,
                    topicId
                )
            }
        }
    }

    /** «شيلي الموقع»: the link stops working, and the files stay on the phone. */
    private fun unpublishSite(topicId: String?) {
        val slug = siteStore.slug
        if (slug.isBlank()) {
            addNora(BiText("ما في موقع منشور.", "There is no published site."), null, topicId)
            return
        }
        scope.launch {
            try {
                MediaApi.unpublishSite(slug)
                addNora(BiText("شلت الموقع. الرابط ما عاد يشتغل.", "The site is down. The link no longer works."), null, topicId)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(BiText("ما قدرت أشيل الموقع.", "I could not take the site down."), null, topicId)
            }
        }
    }

    /** A server file is named, not ignored: a page that looks published and does nothing is worse. */
    private fun refuseServerFiles(files: List<String>): BiText = BiText(
        "الموقع ده ساكن بس، وما بقدر أنشر ملفات سيرفر: " + files.joinToString("، ") +
            ". شيلها أو خلّيها صفحة HTML وCSS وJavaScript.",
        "This is a static site only, and a server file cannot go live: " + files.joinToString(", ") +
            ". Remove it, or keep it HTML, CSS and JavaScript."
    )

    /** The name in the link, taken from the page's own title when there is one. */
    private fun siteTitle(): String {
        val index = siteStore.project.read("index.html").orEmpty()
        return Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE)
            .find(index)?.groupValues?.get(1)?.trim().orEmpty()
    }

    /**
     * Build, and if it fails, fix it herself and build again.
     *
     * Three repairs at most. On each one she gets the compiler's own text, unchanged, and the
     * files it names — nothing else — so a fix stays where the error is. A file she changes
     * that the error never named is said out loud rather than hidden. When the cap is reached
     * she stops and says what is still broken: the plain sentence first, then the compiler.
     */
    private fun startBuildLoop(zip: File, params: JSONObject, topicId: String?) {
        scope.launch {
            var attempt = 0
            var current = zip
            val touched = mutableListOf<String>()
            while (true) {
                when (val outcome = buildOnce(current, params)) {
                    is BuildOutcome.Done -> {
                        addToolFile(mediaJobs.caption("android_build"), outcome.file, topicId)
                        return@launch
                    }
                    is BuildOutcome.Failed -> {
                        if (attempt >= RepairLoop.MAX_REPAIRS) {
                            addNora(RepairLoop.stopText(outcome.error, attempt, touched), null, topicId)
                            return@launch
                        }
                        attempt++
                        // What is wrong, in one plain sentence, before anything is tried.
                        addNora(RepairLoop.diagnose(outcome.error), null, topicId)
                        val note = noteLine(RepairLoop.workingText(attempt), topicId)
                        val repaired = repairOnce(outcome.error, attempt, topicId)
                        clearNote(note)
                        if (repaired.extra.isNotEmpty()) {
                            addNora(RepairLoop.extraFilesText(repaired.extra), null, topicId)
                        }
                        if (!repaired.changed) {
                            addNora(repaired.said, null, topicId)
                            return@launch
                        }
                        touched.addAll(repaired.paths)
                        val rebuilt = projectStore.zip(
                            File(mediaFolder, "project-" + System.currentTimeMillis() + ".zip")
                        )
                        if (rebuilt == null) {
                            addNora(
                                BiText("المشروع فضي، ما في شي أبنيه.", "The project is empty, nothing to build."),
                                null,
                                topicId
                            )
                            return@launch
                        }
                        // A change that touches a screen does not reach a build without a
                        // picture of that screen in the thread first. If it cannot be drawn,
                        // he is told, and the build does not happen.
                        if (repaired.paths.any { ProjectGuide.isScreenFile(it) }) {
                            when (val render = renderOnce(rebuilt)) {
                                is BuildOutcome.Done -> addToolFile(
                                    BiText(
                                        "هيدي الشاشة بعد الإصلاح، قبل البناء.",
                                        "Here is the screen after the fix, before the build."
                                    ),
                                    render.file,
                                    topicId
                                )
                                is BuildOutcome.Failed -> {
                                    addNora(
                                        ProjectGuide.screenshotFailure(render.error),
                                        null,
                                        topicId
                                    )
                                    return@launch
                                }
                            }
                        }
                        current = rebuilt
                    }
                }
            }
        }
    }

    /** One build, waited on to the end. A build gets twenty minutes, not three. */
    private suspend fun buildOnce(zip: File, params: JSONObject): BuildOutcome {
        return try {
            val blob = MediaApi.upload(zip)
            val started = MediaApi.start("android_build", params, listOf(blob))
            var latest = started
            val deadline = System.currentTimeMillis() + 20 * 60_000
            while (System.currentTimeMillis() < deadline) {
                delay(buildPollMillis())
                runCatching { MediaApi.status(started.id) }.onSuccess { latest = it }
                when (latest.status) {
                    "done" -> {
                        val output = latest.outputs.firstOrNull()
                            ?: return BuildOutcome.Failed("البناء خلص بس ما رجع ملف.")
                        val dest = File(mediaFolder, started.id.take(8) + "-" + output.name)
                        MediaApi.download(output.blobId, dest)
                        MediaApi.ack(started.id)
                        return BuildOutcome.Done(dest)
                    }
                    "failed" -> return BuildOutcome.Failed(latest.error ?: "البناء فشل بدون نص.")
                }
            }
            BuildOutcome.Failed("البناء خد أكتر من عشرين دقيقة، ولسه ما خلص.")
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (error: Exception) {
            BuildOutcome.Failed("ما قدرت أوصل للمشغّل: " + (error.message ?: ""))
        }
    }

    /** The screen, drawn off-device: one PNG back, or the runner's own refusal. */
    private suspend fun renderOnce(zip: File): BuildOutcome {
        return try {
            val blob = MediaApi.upload(zip)
            val started = MediaApi.start("android_screenshots", JSONObject(), listOf(blob))
            var latest = started
            val deadline = System.currentTimeMillis() + 8 * 60_000
            while (System.currentTimeMillis() < deadline) {
                delay(buildPollMillis())
                runCatching { MediaApi.status(started.id) }.onSuccess { latest = it }
                when (latest.status) {
                    "done" -> {
                        val output = latest.outputs.firstOrNull()
                            ?: return BuildOutcome.Failed("ما رجع ملف من الرسم.")
                        val dest = File(mediaFolder, "screen-" + started.id.take(8) + "-" + output.name)
                        MediaApi.download(output.blobId, dest)
                        MediaApi.ack(started.id)
                        return BuildOutcome.Done(dest)
                    }
                    "failed" -> return BuildOutcome.Failed(latest.error ?: "ما قدرت أصوّر الشاشة.")
                }
            }
            BuildOutcome.Failed("الرسم خد أكتر من تمان دقايق، ولسه ما خلص.")
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (error: Exception) {
            BuildOutcome.Failed("ما قدرت أوصل للمشغّل: " + (error.message ?: ""))
        }
    }

    /** How often the build is looked at: fifteen seconds, unless a test is watching. */
    private fun buildPollMillis(): Long =
        System.getenv("NORA_BUILD_POLL_MS")?.toLongOrNull()?.coerceAtLeast(50L) ?: 15_000L

    private sealed interface BuildOutcome {
        data class Done(val file: File) : BuildOutcome
        data class Failed(val error: String) : BuildOutcome
    }

    private data class Repaired(
        val changed: Boolean,
        val said: BiText,
        val paths: List<String> = emptyList(),
        val extra: List<String> = emptyList()
    )

    /**
     * One repair round: the error, the files it names, and her answer.
     *
     * She may read before she writes; two tool calls is the ceiling, because a third is a
     * sign she is guessing. Words instead of a tool call mean it is a design decision, and
     * that is where she stops and asks him.
     */
    private suspend fun repairOnce(error: String, attempt: Int, topicId: String?): Repaired {
        val files = projectStore.list()
        val named = RepairLoop.pathsIn(error, files)
        var contents = named.mapNotNull { path -> projectStore.read(path)?.let { path to it } }.toMap()
        val addendum = if (RepairSearch.shouldSearch(error)) "\n\n" + RepairSearch.askAddendum() else ""
        var asked = RepairLoop.askText(error, files, contents, attempt) + addendum

        repeat(2) {
            val reply = runCatching {
                NoraBrain.reply(
                    NoraBrain.Request(
                        text = asked,
                        topicId = topicId,
                        history = TopicContext.window(messages.toList(), topicId),
                        persona = personaStore.persona,
                        memory = memoryStore.forRequest(),
                        tools = toolRegistry.forRequest(),
                        deep = false,
                        records = recordsFor()
                    )
                )
            }.getOrElse { failure ->
                return Repaired(
                    changed = false,
                    said = BiText(
                        "ما قدرت أسأل عن الإصلاح: " + (failure.message ?: ""),
                        "I could not ask about the fix: " + (failure.message ?: "")
                    )
                )
            }
            val call = reply.appToolCall ?: return Repaired(
                changed = false,
                said = BiText(
                    reply.text.ifBlank { "ما عرفت أصلحها." },
                    reply.text.ifBlank { "I could not work out the fix." }
                )
            )
            when (val act = ToolActs.plan(toolRegistry, call.name, call.args)) {
                is ToolAct.ProjectRead -> {
                    val path = act.path
                    val text = projectStore.read(path)
                    if (text == null) {
                        return Repaired(
                            false,
                            BiText("ما في ملف بالمسار ده: " + path, "There is no file at that path: " + path)
                        )
                    }
                    contents = contents + (path to text)
                    asked = RepairLoop.askText(error, files, contents, attempt) + addendum
                }
                is ToolAct.ProjectWrite -> {
                    val before = projectStore.read(act.path)
                    val written = projectStore.write(act.path, act.text)
                    if (!written) {
                        return Repaired(
                            false,
                            BiText(
                                "ما قدرت أكتب المسار ده: " + act.path,
                                "I could not write that path: " + act.path
                            )
                        )
                    }
                    if (before == act.text) {
                        return Repaired(false, RepairLoop.nothingChanged())
                    }
                    val extra = if (act.path in named) emptyList() else listOf(act.path)
                    return Repaired(true, BiText("", ""), listOf(act.path), extra)
                }
                else -> return Repaired(
                    false,
                    BiText(
                        "الإصلاح لازم يكون بـ project_write، وما كان.",
                        "A fix has to be a project_write, and it was not."
                    )
                )
            }
        }
        return Repaired(false, BiText("ما وصلني إصلاح.", "No fix came back."))
    }

    /** A line in the thread that is replaced when it stops being true. */
    private fun noteLine(text: BiText, topicId: String?): String {
        val now = System.currentTimeMillis()
        val id = newId("note")
        messages.add(
            ChatMessage(
                id = id,
                text = text,
                isFromNora = true,
                timeLabel = label(now),
                sentAt = now,
                seq = nextSeq(),
                topicId = topicId
            )
        )
        persist()
        return id
    }

    private fun clearNote(id: String) {
        messages.removeAll { it.id == id }
        persist()
    }

    /** One call to the model for one message, and the answer written beside it. */
    private fun ask(message: ChatMessage) {
        // What kind of thing he said, decided once, before anything else happens.
        val intents = com.manzouma.app.chat.Intents.of(
            message.text.ar.ifBlank { message.text.en },
            hasHistory = messages.count { it.id != message.id } > 1
        )
        val said = message.text.ar.ifBlank { message.text.en }
        // A routine she already knows runs instead of thinking: writing it cost tokens once,
        // running it costs nothing, and the model stays for understanding and judgement. A
        // routine that fails is a fact in the conversation, never a silent retry, and a routine
        // never touches money, publishing or his accounts - those are his decisions.
        val routine = com.manzouma.app.chat.Skills.match(said, skillStore.all())
        if (routine != null) {
            sendingIds = sendingIds + message.id
            sendingStage = sendingStage + (message.id to "بشغّل الروتين…")
            failedIds = failedIds - message.id
            failedReasons = failedReasons - message.id
            scope.launch {
                try {
                    val line = com.manzouma.app.data.CommandTools.run(
                        routine.command,
                        mapOf("args" to routine.args.joinToString(" "))
                    )
                    addNora(line, null, message.topicId)
                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    addNora(
                        BiText(
                            "الروتين «" + routine.name + "» فشل: " + SendFailure.reason(error),
                            "The routine \"" + routine.name + "\" failed: " + SendFailure.reason(error)
                        ),
                        null,
                        message.topicId
                    )
                } finally {
                    sendingIds = sendingIds - message.id
                    sendingStage = sendingStage - message.id
                }
            }
            return
        }
        // What travels with this message, kept so a miss can be written down with it.
        val toolsSent = toolRegistry.forRequest(said, intents)
        sendingIds = sendingIds + message.id
        sendingStage = sendingStage + (message.id to "بيتبعت…")
        failedIds = failedIds - message.id
        failedReasons = failedReasons - message.id
        scope.launch {
            try {
                val reply = NoraBrain.reply(
                    NoraBrain.Request(
                        text = message.text.ar.ifBlank { message.text.en },
                        topicId = message.topicId,
                        history = TopicContext.window(messages.toList(), message.topicId)
                            .filter { it.id != message.id },
                        persona = personaStore.persona,
                        // What she keeps about him, from the phone: the newest facts, the
                        // same ones the memory page shows him.
                        memory = memoryStore.forRequest(),
                        // Only the tools this message could need: the whole registry stays on
                        // the phone, and the request carries the ones that fit.
                        tools = toolsSent,
                        deep = deepOn,
                        records = recordsFor(),
                        // The picture travels with the message: without it she is asked to
                        // work on an image she never receives.
                        attachment = message.attachment?.let { File(it.path) },
                        attachmentKind = message.attachment?.kind?.name?.lowercase(),
                        onSent = {
                            sendingStage = sendingStage + (message.id to "بتفكر…")
                        },
                        // The server still has it: the bubble says that instead of failing.
                        onWaiting = { tries ->
                            sendingStage = sendingStage + (
                                message.id to if (tries <= 1) "السيرفر لسه شغال على الرد…"
                                else "لسه شغال، منتظرة الرد…"
                            )
                        },
                        // The real numbers, from the registry and the engines themselves.
                        requestId = message.id,
                        selfFacts = com.manzouma.app.data.SelfFacts.of(
                            toolCount = toolRegistry.all().size,
                            voiceReady = voice.isReady,
                            memoryCount = memoryStore.all().size,
                            connected = emptyList(),
                            // Read from the phone, not assumed: the files, the chosen voice, and
                            // whether the engine actually loaded. She answered "everything is
                            // fine" about a voice she had never looked at (30 Dec).
                            voiceModel = if (com.manzouma.app.voice.VoiceModels.isReady(appContext)) {
                                "ملفات الصوت موجودة على التلفون"
                            } else {
                                "ملفات الصوت مش موجودة على التلفون"
                            },
                            voiceSelected = com.manzouma.app.data.VoiceSettings.of(appContext)
                                .speaksWith().let { (engine, voice) ->
                                    voice.ifBlank { com.manzouma.app.data.VoiceCatalog.DEFAULT } +
                                        if (engine == "cloud") " (Gemini)" else " (على التلفون)"
                                },
                            voiceEngine = if (voice.isReady) "المحرك محمّل وجاهز" else "المحرك مش محمّل"
                        )
                    )
                )
                // A phone-side tool: she asked for it, the phone runs it, and the result is a
                // message. The blank reply here is expected, not a failure.
                reply.appToolCall?.let { call ->
                    // A tool is about to run on the phone: that is what is happening now.
                    sendingStage = sendingStage + (message.id to "بتنفذ أداة…")
                    // Every tool she can name lands here: a call, a page, a fact to keep, a
                    // reminder, a document, a picture. Nothing is advertised that cannot run.
                    val attached = message.attachment?.let { File(it.path) }
                    when (val act = ToolActs.plan(
                        toolRegistry,
                        call.name,
                        call.args,
                        hasFile = attached?.isFile == true
                    )) {
                        is ToolAct.Images -> {
                            val source = message.attachment?.let { File(it.path) }
                            try {
                                val (line, file) = MediaTools.run(
                                    MediaTools.Call(act.name, act.args), source, mediaFolder
                                )
                                addNora(line, file, message.topicId)
                            } catch (e: ImageOps.Failed) {
                                addNora(
                                    BiText(e.message ?: "ما زبطت", e.message ?: "failed"),
                                    null,
                                    message.topicId
                                )
                            }
                        }
                        is ToolAct.CallApi -> {
                            // «أصلح البناء»: the same loop `android_build` runs, reached without a
                            // file attached - the project she already has on the phone.
                            if (call.name == "repair_start") {
                                val zip = projectStore.zip(
                                    File(mediaFolder, "project-" + System.currentTimeMillis() + ".zip")
                                )
                                if (zip == null) {
                                    addNora(
                                        BiText("المشروع فضي، ما في شي أبنيه.", "The project is empty, nothing to build."),
                                        null,
                                        message.topicId
                                    )
                                } else {
                                    val who = identity.nextVersion("app")
                                    val params = JSONObject().apply {
                                        put("package", who.packageName)
                                        put("version_code", who.versionCode)
                                        put("key_id", who.keyId)
                                    }
                                    addNora(
                                        BiText(
                                            "ببني النسخة " + who.versionCode + " من " + who.packageName +
                                                "، ولو طلع خطأ بصلحه وأعيد البناء.",
                                            "Building version " + who.versionCode + " of " + who.packageName +
                                                ". If it fails I fix it and build again."
                                        ),
                                        null,
                                        message.topicId
                                    )
                                    startBuildLoop(zip, params, message.topicId)
                                }
                                return@launch
                            }
                            // A tool that draws a screen hands back its pictures as well as a
                            // line. The pictures are filed under this message's own key, so a
                            // second message in flight cannot take them or leave this one empty.
                            val shotKey = "msg-" + message.id
                            val said = ToolCalls.run(toolRegistry, call.name, call.args, shotKey)
                            val shots = RenderTools.takeShots(shotKey)
                            addNora(said, shots.firstOrNull(), message.topicId)
                            shots.drop(1).forEach { addNora(BiText("", ""), it, message.topicId) }
                        }
                        is ToolAct.Remember -> saveFact(act.text, "من المحادثة", message.topicId)
                        is ToolAct.Remind -> {
                            val at = act.at
                            if (at == null) {
                                addNora(
                                    BiText(
                                        "محتاجة وقت للتذكير.",
                                        "I need a time for that reminder."
                                    ),
                                    null,
                                    message.topicId
                                )
                            } else {
                                val reminder = reminderStore.add(act.text, at)
                                if (reminder != null) Reminders.schedule(appContext, reminder)
                                val armed = reminder != null && Reminders.isScheduled(appContext, reminder)
                                addNora(
                                    if (armed) {
                                        BiText("تمام، فكّرتك، والمنبّه متسجّل.", "Done, the alarm is set.")
                                    } else {
                                        BiText(
                                            "حاولت أضبط المنبّه وما تأكد إنه انضبط.",
                                            "I tried to set the alarm and could not confirm it."
                                        )
                                    },
                                    null,
                                    message.topicId
                                )
                            }
                        }
                        is ToolAct.Contacts -> {
                            // The phone's own people. Missing permission is a request, not
                            // an empty list that would read as "you have nobody".
                            val found = DeviceReaders.contacts(appContext, act.query)
                            if (found == null) {
                                permissionAsk = "contacts"
                                addNora(DeviceData.noPermission("contacts"), null, message.topicId)
                            } else {
                                addNora(DeviceData.answer(found, act.query), null, message.topicId)
                            }
                        }
                        is ToolAct.Agenda -> {
                            val events = DeviceReaders.agenda(appContext, act.days)
                            if (events == null) {
                                permissionAsk = "calendar"
                                addNora(DeviceData.noPermission("calendar"), null, message.topicId)
                            } else {
                                addNora(
                                    DeviceData.agendaAnswer(events, act.days),
                                    null,
                                    message.topicId
                                )
                            }
                        }
                        is ToolAct.VaultAsk -> {
                            // The secure page, never the secret: the chat carries a link he taps,
                            // and the password is typed on the worker's own page.
                            scope.launch {
                                val made = VaultClient.request(act.label, act.kind)
                                if (made == null) {
                                    addNora(
                                        BiText(
                                            "ما قدرت أعملك صفحة آمنة لـ" + act.label + " هلق.",
                                            "I could not make a secure page for " + act.label + " right now."
                                        ),
                                        null,
                                        message.topicId
                                    )
                                } else {
                                    addNora(
                                        BiText(
                                            "هاي صفحة آمنة لـ" + act.label + ". اضغط الزر واكتب كلمة السر مرة وحدة، وأنا بكمّل تسجيل الدخول.\n" + made.second,
                                            "Here is a secure page for " + act.label + ". Press the button and type the password once, and I will finish the sign-in.\n" + made.second
                                        ),
                                        null,
                                        message.topicId,
                                        actionLabel = BiText("افتح الصفحة الآمنة", "Open the secure page"),
                                        actionUrl = made.second
                                    )
                                }
                            }
                        }
                        is ToolAct.VaultNew -> {
                            scope.launch {
                                val link = VaultClient.generate(act.label)
                                if (link == null) {
                                    addNora(
                                        BiText(
                                            "ما قدرت أولّد كلمة سر لـ" + act.label + " هلق.",
                                            "I could not make a password for " + act.label + " right now."
                                        ),
                                        null,
                                        message.topicId
                                    )
                                } else {
                                    addNora(
                                        BiText(
                                            "عملت كلمة سر قوية لـ" + act.label + " وخزّنتها. اضغط الزر لتشوفها مرة وحدة.\n" + link,
                                            "I made a strong password for " + act.label + " and stored it. Press the button to see it once.\n" + link
                                        ),
                                        null,
                                        message.topicId,
                                        actionLabel = BiText("انسخ كلمة السر", "Copy the password"),
                                        actionUrl = link
                                    )
                                }
                            }
                        }
                        is ToolAct.RunJob -> {
                            // A build is not one job: if it fails she reads the compiler's own
                            // words, fixes the file it names, and builds again.
                            if (act.spec.target == "android_build" && attached != null &&
                                attached.isFile
                            ) {
                                // The build carries the project's identity: same package, the
                                // next version, the key the machine holds.
                                // The source this build is made from is kept under its own
                                // version, so it can be rebuilt later as an update.
                                val preview = identity.of("app", act.params.optString("package"))
                                builds.keep("app", preview.versionCode + 1, projectStore)
                                val who = identity.nextVersion("app", act.params.optString("package"))
                                act.params.put("package", who.packageName)
                                act.params.put("version_code", who.versionCode)
                                act.params.put("key_id", who.keyId)
                                addNora(
                                    BiText(
                                        "ببني النسخة " + who.versionCode + " من " + who.packageName +
                                            "، وبتنزل فوق القديمة.",
                                        "Building version " + who.versionCode + " of " + who.packageName +
                                            ", and it installs over the old one."
                                    ),
                                    null,
                                    message.topicId
                                )
                                startBuildLoop(attached, act.params, message.topicId)
                                return@launch
                            }
                            // The machine's job: the file goes up, the result comes back as a
                            // message with the file on it, exactly like the media tools.
                            if (attached == null || !attached.isFile) {
                                addNora(
                                    BiText(
                                        "ابعتلي الملف مع الطلب.",
                                        "Send me the file with the request."
                                    ),
                                    null,
                                    message.topicId
                                )
                            } else {
                                scope.launch {
                                    try {
                                        val blob = MediaApi.upload(attached)
                                        val job = MediaApi.start(
                                            act.spec.target,
                                            act.params,
                                            listOf(blob)
                                        )
                                        mediaJobs.watch(
                                            job = job,
                                            onDone = { file, done ->
                                                addToolFile(
                                                    mediaJobs.caption(done.tool),
                                                    file,
                                                    message.topicId
                                                )
                                            },
                                            onFailed = { why ->
                                                addNora(BiText(why, why), null, message.topicId)
                                            }
                                        )
                                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                                        throw cancel
                                    } catch (error: Exception) {
                                        addNora(
                                            BiText(
                                                "ما قدرت أبعث الملف للمشغّل.",
                                                "I could not send the file to the machine."
                                            ),
                                            null,
                                            message.topicId
                                        )
                                    }
                                }
                            }
                        }
                        is ToolAct.SiteWrite -> {
                            val written = siteStore.project.writeVerified(act.path, act.text)
                            addNora(
                                if (written) {
                                    BiText(
                                        "كتبت " + act.path + " وتأكدت إنه هو اللي على القرص.",
                                        "Wrote " + act.path + " and read it back to be sure."
                                    )
                                } else {
                                    BiText(
                                        "ما قدرت أكتب المسار ده: " + act.path,
                                        "I could not write that path: " + act.path
                                    )
                                },
                                null,
                                message.topicId
                            )
                        }
                        is ToolAct.SiteRead -> {
                            val text = siteStore.project.read(act.path)
                            addNora(
                                if (text == null) {
                                    BiText(
                                        "ما في ملف بالمسار ده: " + act.path,
                                        "There is no file at that path: " + act.path
                                    )
                                } else {
                                    BiText(text, text)
                                },
                                null,
                                message.topicId
                            )
                        }
                        ToolAct.SiteList -> {
                            val files = siteStore.files()
                            addNora(
                                if (files.isEmpty()) {
                                    BiText("الموقع لسه فاضي.", "The site is empty so far.")
                                } else {
                                    val lines = files.joinToString("\n") { "• " + it }
                                    BiText("ملفات الموقع:\n$lines", "Site files:\n$lines")
                                },
                                null,
                                message.topicId
                            )
                        }
                        ToolAct.SitePreview -> previewSite(message.topicId)
                        is ToolAct.WriteAnswer -> {
                            // The answer she just gave, written where the next step can use it.
                            val answer = messages.lastOrNull { it.isFromNora && !it.deletedForMe }
                                ?.text?.ar.orEmpty()
                            val code = Chain.codeOf(answer)
                            if (code.isBlank()) {
                                addNora(BiText("ما في جواب أكتبه.", "There is no answer to write."), null, message.topicId)
                            } else if (projectStore.writeVerified(act.path, code)) {
                                addNora(
                                    BiText(
                                        "كتبت جوابي في " + act.path + " وتأكدت إنه على القرص.",
                                        "Wrote my answer into " + act.path + " and read it back."
                                    ),
                                    null,
                                    message.topicId
                                )
                            } else {
                                addNora(
                                    BiText("ما قدرت أكتب المسار ده: " + act.path, "I could not write that path: " + act.path),
                                    null,
                                    message.topicId
                                )
                            }
                        }
                        ToolAct.VideoBriefAct -> {
                            val video = message.attachment?.let { File(it.path) }
                            if (video == null || !video.isFile) {
                                addNora(
                                    BiText("ما في فيديو مرفق.", "There is no video attached."),
                                    null,
                                    message.topicId
                                )
                            } else {
                                val sheet = VideoBrief.sheetFile(
                                    appContext,
                                    video,
                                    File(mediaFolder, "video-brief-" + System.currentTimeMillis() + ".jpg")
                                )
                                val frames = if (sheet == null) 0 else VideoBrief.FRAMES
                                addNora(
                                    VideoBrief.note(frames, "", 0L),
                                    sheet,
                                    message.topicId
                                )
                            }
                        }
                        is ToolAct.WriteSheet -> {
                            val rows = SheetWriter.rowsOf(act.text)
                            if (rows.isEmpty()) {
                                addNora(
                                    BiText("ما في بيانات أكتبها.", "There is no data to write."),
                                    null,
                                    message.topicId
                                )
                            } else {
                                val stamp = System.currentTimeMillis()
                                val file = File(mediaFolder, "sheet-" + stamp + ".xlsx")
                                val last = rows.last().lastOrNull().orEmpty()
                                val written = runCatching {
                                    SheetWriter.write(rows, file, sheetName = "الجدول")
                                }.getOrNull()
                                if (written == null || !SheetWriter.verify(file, last)) {
                                    addNora(
                                        BiText(
                                            "الجدول طلع مش سليم، فما بعته.",
                                            "The sheet came out broken, so I did not send it."
                                        ),
                                        null,
                                        message.topicId
                                    )
                                } else {
                                    addToolFile(
                                        BiText("هيدا الجدول، وتأكدت إنه بيفتح.", "Here is the sheet, checked."),
                                        file,
                                        message.topicId
                                    )
                                }
                            }
                        }
                        is ToolAct.ProjectWrite -> {
                            val firstFile = projectStore.list().isEmpty()
                            val written = projectStore.writeVerified(act.path, act.text)
                            // A build file is hers to change; what is kept is the record of it.
                            if (written && ProjectGuide.isBuildFile(act.path)) {
                                addNora(
                                    ProjectGuide.buildNote(act.path, act.text),
                                    null,
                                    message.topicId
                                )
                            }
                            if (written && firstFile) {
                                addNora(ProjectGuide.composeOnly(), null, message.topicId)
                            }
                            addNora(
                                if (written) {
                                    BiText(
                                        "كتبت " + act.path + " وتأكدت إنه هو اللي على القرص.",
                                        "Wrote " + act.path + " and read it back to be sure."
                                    )
                                } else {
                                    BiText(
                                        "ما قدرت أكتب المسار ده: " + act.path,
                                        "I could not write that path: " + act.path
                                    )
                                },
                                null,
                                message.topicId
                            )
                        }
                        is ToolAct.AccountSetupAct -> {
                            addNora(
                                AccountSetup.say(act.platform, AccountSetup.signUpPage(act.platform)),
                                null,
                                message.topicId
                            )
                        }
                        is ToolAct.YouTubeUploadAct -> {
                            val body = JSONObject().apply {
                                put("title", act.title)
                                put("privacy", act.privacy)
                            }
                            val answer = runCatching {
                                com.manzouma.app.net.NoraApi.post("/yt/upload", body)
                            }.getOrNull()
                            addNora(YouTubeUpload.say(answer, act.title), null, message.topicId)
                        }
                        is ToolAct.ChannelStudyAct -> {
                            // The channel's own uploads, from the route the worker already has.
                            val answer = runCatching {
                                com.manzouma.app.net.NoraApi.get("/yt/videos?limit=50")
                            }.getOrNull()
                            if (answer == null) {
                                addNora(
                                    BiText(
                                        "ما قدرت أوصل لبيانات القناة «" + act.channel + "» دلوقتي. " +
                                            "جرّب تاني، أو ابعتلي لينك القناة وأنا أقراها من المتصفح.",
                                        "I could not reach the numbers for \"" + act.channel + "\" right now. " +
                                            "Try again, or send me the channel link and I will read it in the browser."
                                    ),
                                    null,
                                    message.topicId
                                )
                            } else {
                                val posts = ChannelStudy.postsFrom(answer)
                                addNora(
                                    ChannelStudy.render(ChannelStudy.study(posts, act.retention), act.channel),
                                    null,
                                    message.topicId
                                )
                            }
                        }
                        is ToolAct.SpeakReply -> {
                            // «بصوتك»: the answer already in the thread, made audible. The words
                            // are not repeated and nothing new is said - only the sound arrives.
                            val spoken = reply.text.ifBlank {
                                messages.lastOrNull { it.isFromNora && it.text.ar.isNotBlank() }
                                    ?.text?.ar.orEmpty()
                            }
                            speakReply(spoken, message.topicId ?: message.id)
                        }
                        is ToolAct.VoiceTalk -> {
                            if (act.action == "stop" || act.action == "قفل") {
                                addNora(
                                    liveTalk?.end() ?: BiText(
                                        "إحنا مش بنتكلم دلوقتي.",
                                        "We are not talking right now."
                                    ),
                                    null,
                                    message.topicId
                                )
                                liveTalk = null
                            } else if (!PhoneEars.available(appContext)) {
                                addNora(
                                    BiText(
                                        "التلفون ده ما فيهوش محرك كلام مدمج، فما أقدر أسمعك من هنا. " +
                                            "لو تحب، ابعتلي رسالة صوتية وأنا أسمعها.",
                                        "This phone has no built-in speech recogniser, so I cannot hear you live. " +
                                            "Send me a voice note and I will listen to it."
                                    ),
                                    null,
                                    message.topicId
                                )
                            } else {
                                val talk = liveTalk ?: LiveTalk(
                                    scope = scope,
                                    speak = { reply -> speakLive(reply, message.topicId) },
                                    answer = { heard -> liveAnswer(heard) },
                                    stopSpeaking = { liveStop() }
                                ).also { liveTalk = it }
                                addNora(talk.begin(PhoneEars(appContext)), null, message.topicId)
                            }
                        }
                        ToolAct.ImageTextAct -> {
                            addNora(
                                ImageText.read(PhoneOcr(appContext), attached),
                                null,
                                message.topicId
                            )
                        }
                        ToolAct.ProjectReviewAct -> {
                            val files = projectStore.list().mapNotNull { path ->
                                projectStore.read(path)?.let { path to it }
                            }
                            addNora(
                                ProjectReview.render(ProjectReview.review(files)),
                                null,
                                message.topicId
                            )
                        }
                        is ToolAct.ProjectRead -> {
                            val text = projectStore.read(act.path)
                            addNora(
                                if (text == null) {
                                    BiText(
                                        "ما في ملف بالمسار ده: " + act.path,
                                        "There is no file at that path: " + act.path
                                    )
                                } else {
                                    BiText(text, text)
                                },
                                null,
                                message.topicId
                            )
                        }
                        ToolAct.ProjectList -> {
                            val files = projectStore.list()
                            addNora(
                                if (files.isEmpty()) {
                                    BiText("المشروع لسه فاضي.", "The project is empty so far.")
                                } else {
                                    val lines = files.joinToString("\n") { "• " + it }
                                    BiText("ملفات المشروع:\n$lines", "Project files:\n$lines")
                                },
                                null,
                                message.topicId
                            )
                        }
                        ToolAct.ProjectZip -> {
                            val stamp = System.currentTimeMillis()
                            val zip = projectStore.zip(File(mediaFolder, "project-$stamp.zip"))
                            addNora(
                                if (zip == null) {
                                    BiText(
                                        "المشروع فاضي، ما في شي أضغطه.",
                                        "The project is empty, there is nothing to zip."
                                    )
                                } else {
                                    BiText("هيدا المشروع، جاهز للبناء.", "Here is the project, ready to build.")
                                },
                                zip,
                                message.topicId
                            )
                        }
                        is ToolAct.WriteSlides -> writeSlides(act.text, message.topicId)
                        is ToolAct.WriteDocument -> writeDocument(
                            act.text,
                            if (act.pdf) "pdf" else "docx",
                            message.topicId
                        )
                        is ToolAct.OpenPage -> {
                            openPage = act.page
                            addNora(
                                if (act.page == "close") {
                                    BiText("قفلتها.", "Closed.")
                                } else {
                                    BiText("فتحتها.", "Opened.")
                                },
                                null,
                                message.topicId
                            )
                        }
                        is ToolAct.Refused -> addNora(act.said, null, message.topicId)
                    }
                    return@launch
                }

                // A job on the runner: she already said it is being made. The file lands as a message.
                reply.jobs.forEach { job ->
                    mediaJobs.watch(
                        job = MediaApi.Job(job.id, job.tool, "queued", null, emptyList()),
                        onDone = { file, done ->
                            addToolFile(mediaJobs.caption(done.tool), file, message.topicId)
                        },
                        onFailed = { why ->
                            addNora(
                                if (job.tool == "android_screenshots") {
                                    ProjectGuide.screenshotFailure(why)
                                } else {
                                    BiText(why, why)
                                },
                                null,
                                message.topicId
                            )
                        }
                    )
                }

                // A blank reply is not a failure when a job was started: the file is still
                // on its way and lands as its own message, so there is no bubble to add here.
                val jobStarted = reply.jobs.isNotEmpty()
                // A blank reply is only a failure when nothing else carried the turn: a tool
                // that ran or a file on its way has already said something.
                if (reply.text.isBlank() && !jobStarted && reply.appToolCall == null) {
                    addNora(
                        BiText(
                            "ما رجعش رد من السيرفر على الرسالة دي. دوس على إعادة المحاولة.",
                            "No answer came back from the server for that message. Tap retry."
                        ),
                        null,
                        message.topicId
                    )
                }
                reply.deepRemaining?.let {
                    deepRemaining = it
                    personaStore.deepRemaining = it
                    personaStore.deepDay = today()
                }
                if (reply.text.isNotBlank()) {
                    val at = System.currentTimeMillis()
                    messages.add(
                        ChatMessage(
                            id = "nora-$at",
                            text = BiText(reply.text, reply.text),
                            isFromNora = true,
                            timeLabel = label(at),
                            sentAt = at,
                            seq = nextSeq(),
                            // The answer joins the message it answers: that message is its
                            // topic's root, and every reply stays inside it.
                            topicId = message.topicId ?: message.id
                        )
                    )
                    persist()
                    // «فكّرني»: the phone's own alarm takes the time she named, and it rings
                    // with the app closed.
                    val reminderAt = reply.reminderAt
                    val reminderText = reply.reminderText
                    if (reminderAt != null && reminderText != null) {
                        reminderStore.add(reminderText, reminderAt)?.let { reminder ->
                            Reminders.schedule(appContext, reminder)
                        }
                    }
                    // Only what he asked to keep. A question about her own abilities is not a
                    // fact about him, and nothing is written unless he says "احفظي".
                    val toKeep = MemoryRules.accepted(
                        message.text.ar.ifBlank { message.text.en },
                        reply.memory
                    )
                    if (toKeep.isNotEmpty()) {
                        var kept = false
                        toKeep.forEach { fact ->
                            if (memoryStore.add(fact, "من المحادثة") != null) kept = true
                        }
                        if (kept) {
                            memoryFacts = memoryStore.all()
                            mirror()
                        }
                    }
                    // A picture made for this answer: it travels inside the reply as base64,
                    // so it is written to a file and shown as a picture message. The text
                    // answer above stands whether or not this works.
                    reply.imageBase64?.let { data ->
                        runCatching {
                            val bytes = android.util.Base64.decode(data, android.util.Base64.DEFAULT)
                            val file = File(mediaFolder, "nora-image-" + System.currentTimeMillis() + ".jpg")
                            if (!com.manzouma.app.data.AtomicFile.write(file) { bytes } ||
                                ImageOps.sizeOf(file) == null
                            ) {
                                throw IllegalStateException("the picture that came back will not open")
                            }
                            addNora(BiText("هيدي الصورة.", "Here is the picture."), file, message.topicId)
                        }.onFailure { error ->
                            addNora(
                                BiText(
                                    "الصورة اتولدت بس ما قدرت أحفظها على الموبايل: " + (error.message ?: "").take(60),
                                    "The picture was made but I could not save it: " + (error.message ?: "").take(60)
                                ),
                                null,
                                message.topicId
                            )
                        }
                    }
                    // The one change that can silently take a capability away: if she says she
                    // cannot do something, that is written down with what travelled.
                    if (com.manzouma.app.data.ChooserLog.looksLikeMiss(reply.text)) {
                        com.manzouma.app.data.ChooserLog.record(
                            File(appContext.filesDir, "nora"),
                            said,
                            intents.name,
                            toolsSent,
                            reply.text
                        )
                    }
                    // His voice note is answered with a voice note: that is what he asked for,
                    // three times tonight. A spoken reply is never the only copy - the words
                    // are already in the thread above it.
                    val heardByVoice = message.attachment?.kind == ChatAttachmentKind.VOICE
                    if (heardByVoice || asksForVoice(message.text.ar.ifBlank { message.text.en })) {
                        speakReply(reply.text, message.topicId ?: message.id)
                    }
                    asksForDocument(message.text.ar.ifBlank { message.text.en })?.let { kind ->
                        writeDocument(reply.text, kind, message.topicId ?: message.id)
                    }
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                // Leaving the screen is not a failed send: nothing to report, nothing to retry.
                throw cancel
            } catch (error: Exception) {
                // Never silence: the failure is a line in the conversation, with its reason,
                // and the message keeps its retry.
                failedIds = failedIds + message.id
                // The reason is a fact beside his message, with the retry - not a bubble
                // from her, because a canned sentence is not her voice.
                failedReasons = failedReasons + (message.id to SendFailure.reason(error))
            } finally {
                sendingIds = sendingIds - message.id
                sendingStage = sendingStage - message.id
            }
        }
    }

    /**
     * One way into memory, and one honest answer about it.
     *
     * Both routes - «احفظي» taken straight out of his sentence, and the model calling
     * `memory_save` - come through here, so neither can announce a save that did not happen.
     */
    private fun saveFact(text: String, source: String, topicId: String?) {
        val kept = memoryStore.add(text, source)
        if (kept != null) {
            memoryFacts = memoryStore.all()
            mirror()
        }
        // The store answers null both for a fact it already had and for one too thin to keep;
        // only the first is a save he can be told about.
        val already = kept == null && memoryStore.all().any { it.text.contains(text.take(24)) }
        addNora(MemoryKeeper.savedLine(kept != null, already), null, topicId)
    }

    /** A cue that fires on the word he said, never on a piece of a longer word (see [Cues]). */
    private fun mentions(lowered: String, cue: String): Boolean =
        com.manzouma.app.data.Cues.mentions(lowered, cue)

    /** «رابط نسخة الدريف» / «link to the Drive copy»: he wants the link in the chat. */
    private fun asksForDriveLink(text: String): Boolean {
        val lowered = text.lowercase()
        val aboutDrive = mentions(lowered, "الدريف") || mentions(lowered, "drive")
        val aboutLink = mentions(lowered, "رابط") || mentions(lowered, "link")
        return aboutDrive && aboutLink
    }

    /** «امسحي النسخة من الدريف»: the copy in Drive, not the memory on the phone. */
    private fun asksToDeleteDriveCopy(text: String): Boolean {
        val lowered = text.lowercase()
        val aboutDrive = mentions(lowered, "الدريف") || mentions(lowered, "drive")
        val aboutCopy = mentions(lowered, "نسخة") || mentions(lowered, "copy")
        val delete = listOf("امسح", "احذف", "شيل", "delete", "remove").any { mentions(lowered, it) }
        return aboutDrive && aboutCopy && delete
    }

    /** One match goes straight; more than one is shown as a numbered list for him to pick. */
    private fun forget(ask: MemoryKeeper.DeleteAsk, topicId: String?) {
        val matches = if (ask.thisOne) memoryStore.all().take(1) else memoryStore.find(ask.query)
        when {
            matches.isEmpty() ->
                addNora(BiText("ما لقيت شي بهالحكي.", "I have nothing like that."), null, topicId)
            matches.size == 1 -> removeFact(matches.first(), topicId)
            else -> {
                deleteCandidates = matches.take(6)
                val lines = deleteCandidates
                    .mapIndexed { index, fact -> "${index + 1}. " + fact.text }
                    .joinToString("\n")
                addNora(
                    BiText(
                        "في كذا شي بهالحكي:\n$lines\nقولي رقم اللي بتمسحه.",
                        "More than one fits:\n$lines\nTell me the number to delete."
                    ),
                    null,
                    topicId
                )
            }
        }
    }

    private fun removeFact(fact: MemoryFact, topicId: String?) {
        if (memoryStore.remove(fact.id)) {
            memoryFacts = memoryStore.all()
            mirror()
        }
        addNora(MemoryKeeper.deleted(), null, topicId)
    }

    /**
     * «تحويل لنص»: the note goes to the runner's own speech recogniser and comes back as words.
     *
     * Nothing heavy runs on the phone, and nothing new is asked of the worker: the tool is
     * already in its registry, and the file the job returns is the transcript.
     */
    private fun transcribe(message: ChatMessage) {
        val attachment = message.attachment ?: return
        val file = File(attachment.path)
        if (!file.isFile) return
        scope.launch {
            try {
                val blob = MediaApi.upload(file, mime = audioMime(file.name))
                val job = MediaApi.start(
                    "audio_transcribe",
                    JSONObject().apply {
                        put("format", "txt")
                        put("language", "ar")
                    },
                    listOf(blob)
                )
                mediaJobs.watch(
                    job = job,
                    onDone = { result, _ ->
                        val text = runCatching { result.readText() }.getOrDefault("").trim()
                        addNora(
                            if (text.isBlank()) {
                                BiText("التفريغ رجع فاضي.", "The transcript came back empty.")
                            } else {
                                BiText(text, text)
                            },
                            null,
                            message.topicId ?: message.id
                        )
                    },
                    onFailed = { why -> addNora(BiText(why, why), null, message.topicId ?: message.id) }
                )
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(
                    BiText("ما قدرت أفرّغ هالتسجيل.", "I could not transcribe this note."),
                    null,
                    message.topicId ?: message.id
                )
            }
        }
    }

    /** The audio file's own type, so the runner reads it as sound and not as bytes. */
    private fun audioMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "m4a", "mp4", "aac" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        else -> "audio/mp4"
    }

    /** Adds a tool the way he asked: draft, one harmless call, then the truth about it. */
    private fun addTool(wanted: String, topicId: String?) {
        scope.launch {
            val spec = draftManifest(wanted)
            if (spec == null) {
                addNora(
                    BiText(
                        "ما قدرت أفهم الأداة من كلامك، فما ضفت شي.",
                        "I could not work out that tool from what you said, so nothing was added."
                    ),
                    null,
                    topicId
                )
                return@launch
            }
            val outcome = ToolAdder.install(toolRegistry, spec)
            addNora(outcome.said, null, topicId)
        }
    }

    /** One small call to her, asking only for the tool's description as JSON. */
    private suspend fun draftManifest(wanted: String): com.manzouma.app.data.ToolSpec? {
        val instruction = "اكتب وصف أداة API على شكل JSON فقط بلا أي كلام تاني، بالشكل ده: " +
            "{\"id\":\"short_name\",\"title\":\"اسم قصير\",\"about\":\"شو بتعمل بسطر\"," +
            "\"kind\":\"api\",\"target\":\"GET https://example.com/path?q={query}\"," +
            "\"inputs\":[{\"name\":\"query\",\"type\":\"text\"}],\"returns\":\"text\"}. " +
            "الأداة المطلوبة: " + wanted
        val body = JSONObject().apply {
            put("text", instruction)
            put("deep", false)
            put("history", org.json.JSONArray())
            put("persona", JSONObject().apply {
                put("name", personaStore.persona.name)
                put("dialect", personaStore.persona.dialect.wire)
                put("mood", personaStore.persona.mood)
                put("voice", personaStore.persona.voice)
            })
            put("memory", org.json.JSONArray())
            put("tools", org.json.JSONArray())
        }
        val answer = runCatching { com.manzouma.app.net.NoraApi.post("/chat", body) }.getOrNull()
            ?: return null
        return ToolAdder.manifestFrom(answer.optString("reply"))
    }

    /** The runner's list of tools, brought into the phone's registry. */
    private fun syncTools(report: Boolean = false, topicId: String? = null) {
        scope.launch {
            val names = runCatching { MediaApi.tools() }.getOrElse { emptyList() }
            val added = if (names.isEmpty()) 0 else toolRegistry.mergeRemote(names)
            if (report) {
                addNora(
                    when {
                        names.isEmpty() -> BiText(
                            "ما قدرت أجيب قائمة الأدوات من الجهاز.",
                            "I could not get the tool list from the machine."
                        )
                        added == 0 -> BiText(
                            "الأدوات عندي متل ما هي، ما في جديد.",
                            "My tools are up to date, nothing new."
                        )
                        else -> BiText(
                            "ضفت " + added + " أداة جديدة من الجهاز.",
                            "I added " + added + " new tools from the machine."
                        )
                    },
                    null,
                    topicId
                )
            }
        }
    }

    /** The last picture in the thread, changed the way he asked. */
    private fun editLastPicture(request: ChatMessage, instruction: String, topicId: String?) {
        val picture = messages.lastOrNull {
            it.id != request.id && it.attachment?.kind == ChatAttachmentKind.IMAGE && !it.deletedForMe
        }
        if (picture == null) {
            addNora(BiText("ما في صورة أعدّلها.", "There is no picture to change."), null, topicId)
            return
        }
        val source = File(picture.attachment!!.path)
        if (!source.isFile) {
            addNora(BiText("الصورة مش موجودة على الجهاز.", "The picture is not on the phone."), null, topicId)
            return
        }
        scope.launch {
            try {
                val edited = File(mediaFolder, "edited-" + System.currentTimeMillis() + ".jpg")
                ImageEdit.edit(source, instruction, edited)
                // The edit comes back at 1024: it goes through the runner's upscaler so he gets
                // a full-size picture back, not a small one.
                val line = BiText(
                    "هيدي الصورة بعد التعديل، وبنفس الحجم الكبير. التكوين والأشياء والنور متل ما هنن، بس التفاصيل الصغيرة متل شعار أو وجه ممكن تتحرك شوي.",
                    "Here it is, changed and back at full size. Composition, objects and light are the same; a small logo or a face can shift a little."
                )
                val blob = MediaApi.upload(edited, mime = "image/jpeg")
                val job = MediaApi.start(
                    "image_upscale",
                    JSONObject().apply { put("scale", 2) },
                    listOf(blob)
                )
                mediaJobs.watch(
                    job = job,
                    onDone = { big, _ -> addNora(line, big, topicId) },
                    // No upscale means the edited picture at its own size, and it says so.
                    onFailed = {
                        addNora(
                            BiText(
                                "هيدي الصورة بعد التعديل بحجم ١٠٢٤. التكبير ما زبط هالمرة.",
                                "Here it is changed at 1024. The enlargement did not go through this time."
                            ),
                            edited,
                            topicId
                        )
                    }
                )
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(BiText("ما قدرت أعدّل الصورة.", "I could not change the picture."), null, topicId)
            }
        }
    }

    /** The last voice note in the thread, transcribed. */
    private fun transcribeLastVoice(request: ChatMessage, topicId: String?) {
        val note = messages.lastOrNull {
            it.id != request.id && it.attachment?.kind == ChatAttachmentKind.VOICE && !it.deletedForMe
        }
        if (note == null) {
            addNora(BiText("ما في مقطع صوتي أفرّغه.", "There is no voice note to transcribe."), null, topicId)
            return
        }
        transcribe(note)
    }

    /** Her voice on words that are not a reply: the approved voice, and a voice note in the thread. */
    private fun speakText(text: String, topicId: String?) {
        if (text.isBlank()) return
        scope.launch {
            try {
                val file = File(mediaFolder, "nora-read-" + System.currentTimeMillis() + ".wav")
                voice.speak(text, file)
                addNora(BiText("هيدي القراءة.", "Here it is, read aloud."), file, topicId)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                // The words are the point: a voice that cannot be made never costs him the text
                // he asked to hear. The reason goes to the app's log, not into the chat.
                addNora(BiText(text, text), null, topicId)
                com.manzouma.app.voice.VoiceLog.note(appContext, "speakText: " + (error.message ?: error.toString()))
            }
        }
    }

    /**
     * He asked to hear her: «صوت», «بصوتك», «كلمني», «بالفون», «مش شات» or the word in English.
     * The cues live in VoiceAsks so the rule is one place and is tested there.
     */
    private fun asksForVoice(text: String): Boolean =
        com.manzouma.app.data.VoiceAsks.wantsVoiceReply(text)

    /**
     * The answer, spoken. The voice is made on the phone and lands as an ordinary voice note,
     * so it plays and saves like anything he records himself.
     */
    private fun speakReply(text: String, topicId: String?) {
        if (text.isBlank()) return
        // One answer, one voice note: the tool and the automatic voice reply can both reach
        // here in the same turn, and he must not get the same note twice.
        val now = System.currentTimeMillis()
        if (text == lastSpokenText && now - lastSpokenAtMs < 5000L) return
        lastSpokenText = text
        lastSpokenAtMs = now
        scope.launch {
            try {
                val file = File(mediaFolder, "nora-voice-" + System.currentTimeMillis() + ".wav")
                voice.speak(text, file)
                addNora(
                    BiText("هيدي رسالة صوتية.", "Here is a voice note."),
                    file,
                    topicId
                )
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Throwable) {
                // His decision, 30 Dec: he asked for a voice, so he is told that it did not come.
                // One short sentence and nothing else - no reason, no error text, no step names -
                // and the reason goes to the app's own log where it can be read.
                com.manzouma.app.voice.VoiceLog.note(appContext, "speakReply: " + (error.message ?: error.toString()))
                addNora(com.manzouma.app.voice.VoiceFailure.NOT_THIS_TIME, null, topicId)
            }
        }
    }

    /** "ملف وورد" or "PDF": which document he asked for, or null. */
    private fun asksForDocument(text: String): String? {
        val lowered = text.lowercase()
        return when {
            PDF_ASKS.any { mentions(lowered, it) } -> "pdf"
            WORD_ASKS.any { mentions(lowered, it) } -> "docx"
            else -> null
        }
    }

    /**
     * The answer, written out as a file he can open elsewhere. Made on the phone: no service,
     * no key, and it works with the network off.
     */
    /**
     * The words as a presentation: the first line is the deck's title, and every line that
     * starts with «#» opens a new slide. The file is checked by opening it again before it is
     * sent, the same way a document is.
     */
    private fun writeSlides(text: String, topicId: String?) {
        if (text.isBlank()) return
        scope.launch {
            try {
                val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                val title = lines.firstOrNull().orEmpty()
                val slides = ArrayList<com.manzouma.app.docs.SlideWriter.Slide>()
                var heading = ""
                val body = ArrayList<String>()
                fun flush() {
                    if (heading.isNotBlank() || body.isNotEmpty()) {
                        slides.add(com.manzouma.app.docs.SlideWriter.Slide(heading, body.toList()))
                    }
                    heading = ""
                    body.clear()
                }
                lines.drop(1).forEach { line ->
                    if (line.startsWith("#")) {
                        flush()
                        heading = line.removePrefix("#").trim()
                    } else {
                        body.add(line)
                    }
                }
                flush()
                val stem = fileStem(text)
                var file = File(mediaFolder, stem + ".pptx")
                if (file.exists()) {
                    file = File(mediaFolder, stem + "-" + System.currentTimeMillis() + ".pptx")
                }
                com.manzouma.app.docs.SlideWriter.write(slides, file, title = title)
                val parts = runCatching {
                    java.util.zip.ZipFile(file).use { zip ->
                        zip.getEntry("ppt/presentation.xml") != null &&
                            zip.getEntry("ppt/slides/slide1.xml") != null
                    }
                }.getOrDefault(false)
                if (!parts || file.length() < 500) {
                    addNora(
                        BiText(
                            "الملف طلع مش سليم، فما بعته.",
                            "The file came out broken, so I did not send it."
                        ),
                        null,
                        topicId
                    )
                } else {
                    addNora(
                        BiText(
                            "هيدا العرض، وتأكدت إنه بيفتح.",
                            "Here is the presentation, checked and openable."
                        ),
                        file,
                        topicId
                    )
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(BiText("ما قدرت أعمل العرض.", "I could not make the presentation."), null, topicId)
            }
        }
    }

    private fun writeDocument(text: String, kind: String, topicId: String?) {
        if (text.isBlank()) return
        scope.launch {
            try {
                val stamp = System.currentTimeMillis()
                val title = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(60).orEmpty()
                val stem = fileStem(text)
                var file = File(mediaFolder, stem + "." + kind)
                if (file.exists()) file = File(mediaFolder, stem + "-" + stamp + "." + kind)
                if (kind == "pdf") {
                    DocWriter.writePdf(text, file, title = title)
                } else {
                    DocWriter.writeDocx(text, file, title = title)
                }
                // A file that came out empty or truncated is not a document: it is checked
                // before it is offered, not after he tries to open it.
                if (!DocWriter.verify(file, kind)) {
                    addNora(
                        BiText(
                            "الملف طلع مش سليم، فما بعته.",
                            "The file came out broken, so I did not send it."
                        ),
                        null,
                        topicId
                    )
                } else {
                    addNora(BiText("هيدا الملف، وتأكدت إنه بيفتح.", "Here is the file, checked and openable."), file, topicId)
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                addNora(BiText("ما قدرت أعمل الملف.", "I could not make the file."), null, topicId)
            }
        }
    }

    /** The file's name, taken from the first thing the answer says. */
    private fun fileStem(text: String): String {
        val first = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val cleaned = first.filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }.trim()
        val stem = cleaned.replace(Regex("\\s+"), " ").take(40).trim()
        return stem.ifBlank { "nora-" + System.currentTimeMillis() }
    }

    private companion object {
        /** Where the machine's key is kept in the vault. */
        const val NODE_KEY_NAME = "machine"

        /** The five seconds the undo strip stands for. */
        const val UNDO_WINDOW_MS = 5000L
        val PDF_ASKS = listOf("pdf", "بي دي اف", "بيدياف")
        val WORD_ASKS = listOf("وورد", "word", "docx", "مستند")
    }
    /** Her half of the live conversation: the answer itself, from the same model as the chat. */
    private suspend fun liveAnswer(heard: String): String {
        answerModeFrom(heard)
        val body = JSONObject().apply {
            put("text", heard)
            put("deep", false)
            put("history", org.json.JSONArray())
            put("persona", JSONObject().apply {
                put("name", personaStore.persona.name)
                put("dialect", personaStore.persona.dialect.wire)
                put("mood", personaStore.persona.mood)
                put("voice", personaStore.persona.voice)
            })
            put("memory", org.json.JSONArray())
            put("tools", org.json.JSONArray())
        }
        val answer = runCatching { com.manzouma.app.net.NoraApi.post("/chat", body) }.getOrNull()
            ?: return ""
        return answer.optString("reply").trim()
    }

    /**
     * Her answer inside the live conversation. It always lands in the chat as a message, and it
     * is also spoken when his answer mode is voice — he switches between the two by saying so,
     * the same way he says anything else.
     */
    private suspend fun speakLive(text: String, topicId: String?) {
        if (text.isBlank()) return
        addNora(BiText(text, text), null, topicId)
        if (!liveVoice) return
        runCatching {
            val file = File(mediaFolder, "nora-live-" + System.currentTimeMillis() + ".wav")
            voice.speak(text, file)
            playAndWait(file)
            addNora(BiText("هيدي رسالة صوتية.", "Here is a voice note."), file, topicId)
        }
    }

    /** His own words choose the answer mode, mid-conversation, with no setting to find. */
    private fun answerModeFrom(heard: String) {
        liveVoice = com.manzouma.app.data.AnswerMode.from(heard, liveVoice)
    }

    /** Plays her answer and waits for it to finish, so the next turn does not talk over it. */
    private suspend fun playAndWait(file: File) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val player = android.media.MediaPlayer()
        livePlayer = player
        try {
            player.setDataSource(file.path)
            player.prepare()
            val done = kotlinx.coroutines.CompletableDeferred<Unit>()
            player.setOnCompletionListener { done.complete(Unit) }
            player.setOnErrorListener { _, _, _ -> done.complete(Unit); true }
            player.start()
            kotlinx.coroutines.withTimeoutOrNull(120_000) { done.await() }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (error: Exception) {
            // Nothing to play, nothing to say about it: the loop goes on listening.
        } finally {
            runCatching { player.release() }
            if (livePlayer === player) livePlayer = null
        }
    }

    /** He spoke over her: her voice stops where it is. */
    private fun liveStop() {
        val player = livePlayer ?: return
        livePlayer = null
        runCatching { player.stop() }
        runCatching { player.release() }
    }

}
