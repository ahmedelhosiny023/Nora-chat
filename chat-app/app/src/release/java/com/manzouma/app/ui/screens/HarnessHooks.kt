package com.manzouma.app.ui.screens

/**
 * The render switches, in a release build: constants at their resting values.
 *
 * The real object lives in the debug source set, where the screenshot tests can set a
 * state a finger would produce. A release build has no such object: nothing in the app can
 * put the page in a state the user did not reach, and there is no field left to write to.
 */
internal object HarnessHooks {
    val section: String? = null
    val selectedShortIds: List<String> = emptyList()
    val scrollChatToEnd: Boolean = false
    val renderSection: String? = null
    val renderReactionFor: String? = null
    val renderReplyToId: String? = null
    val renderSwipeProgress: Float = 0f
    val renderSwipeFor: String? = null
    val renderMediaOpen: Boolean = false
    val renderMediaSelected: Int = 0
    val renderMediaThumbs: Boolean = false
    val renderMediaPreview: Boolean = false
    val renderMediaPreviewKind: String = ""
    val renderMediaConfirm: Boolean = false
    val renderStatic: Boolean = false
    val renderConnectionOnline: Boolean? = null
    val renderLastSeenAt: Long? = null
    val rectBubbles: Boolean = false
    val renderHeaderMenu: Boolean = false
    val renderPagesMenu: Boolean = false
    val renderRecording: Boolean = false
    val renderVoicePending: Boolean = false
    val renderAttachMenu: Boolean = false
    val renderTopicsOpen: Boolean = false
    val renderMemoryOpen: Boolean = false
    val renderRemindersOpen: Boolean = false
    val renderConnectionsOpen: Boolean = false
    val renderSecurityOpen: Boolean = false
    val renderSettingsOpen: Boolean = false
    val renderSearchOpen: Boolean = false
    val renderSearchQuery: String = ""
    val renderCirclesPressed: Boolean = false
    val renderClearConfirm: Boolean = false
    val renderBubbleMenuFor: String? = null
    val renderSelectedIds: List<String> = emptyList()
    val renderOpenTopicId: String? = null
    val renderPhotoViewerPath: String? = null
    val renderComposerDraft: String? = null
    val renderVoicePeaks: List<Float> = emptyList()
}
