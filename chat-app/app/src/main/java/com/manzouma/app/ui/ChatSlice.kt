package com.manzouma.app.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.data.ChatSearchHit
import com.manzouma.app.data.SeedRepository

/**
 * What the chat page draws, and nothing else. Copied from the app's own slice so the page
 * compiles unchanged; the cloud-only fields stay, empty, because the page still reads them.
 */
data class ChatSlice(
    val language: AppLanguage = AppLanguage.AR,
    // The page's own picture behind the thread, and the chat's own over it.
    val customBackground: ImageBitmap? = null,
    val chatBackground: ImageBitmap? = null,
    val chatMessages: List<ChatMessage> = SeedRepository.initialChatMessages,
    val failedCloudIds: Set<String> = emptySet(),
    // Why each failed message did not go through: a fact shown beside his own message,
    // never a sentence in her voice.
    val failedReasons: Map<String, String> = emptyMap(),
    // What is actually happening to a message that is on its way: "بيتبعت…" until the bytes
    // leave, then "بتفكر…" while the server thinks. Both are true when they are shown.
    val sendingStage: Map<String, String> = emptyMap(),
    val sendingIds: Set<String> = emptySet(),
    val hasOlderMessages: Boolean = false,
    val searchHits: List<ChatSearchHit> = emptyList(),
    val searchHasMore: Boolean = false,
    val feedbackBanner: BiText? = null,
    val mediaProgress: Float? = null,
    // Deep thinking: whether the switch is on, and what today has left of its allowance.
    // Who she is, for the settings sheet.
    val persona: com.manzouma.app.data.Persona = com.manzouma.app.data.Persona(),
    val deepOn: Boolean = false,
    val deepRemaining: Int? = null,
    // What she keeps about him, on the phone, and the Drive folder the copy lives in.
    val memoryFacts: List<com.manzouma.app.data.MemoryFact> = emptyList(),
    // What the phone will bring back, soonest first.
    val reminders: List<com.manzouma.app.data.Reminder> = emptyList(),
    // What she can call: the runner's tools and the phone's own, as the phone describes them.
    val tools: List<com.manzouma.app.data.ToolSpec> = emptyList(),
    val driveFolder: String? = null,
    val driveSyncedAt: Long? = null,
    // The copy on the server, and whether this phone is allowed to write over it yet.
    val cloudSavedAt: Long? = null,
    val cloudSynced: Boolean = false,
    // A page she asked to open: the page reads it once, opens, and clears it.
    val openPage: String? = null,
    // A permission the phone is missing, raised once so the screen can ask him for it.
    val permissionAsk: String? = null,
    // Which rows the phone already knows are connected, by connector id.
    val connectedAccounts: Set<String> = emptySet(),
    // Which services the worker says are actually granted, by connector id. Empty means it
    // has not said, and the rows fall back to the account-level answer.
    val grantedServices: Set<String> = emptySet(),
    // Why the worker says a row cannot be linked, by connector id. Absent means it said nothing.
    val blockedAccounts: Map<String, String> = emptyMap(),
    // The security page: the three permissions, the vault, and his machine.
    val permissions: List<com.manzouma.app.ui.screens.PermissionRow> = emptyList(),
    val vaultHasMaster: Boolean = false,
    val vaultOpen: Boolean = false,
    val nodeAddress: String = "",
    val nodeHasKey: Boolean = false,
    val nodeSaid: String? = null
)
