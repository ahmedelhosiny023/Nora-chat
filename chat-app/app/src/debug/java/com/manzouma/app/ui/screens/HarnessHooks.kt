package com.manzouma.app.ui.screens

/**
 * The switches a render uses: a still cannot tap, so the state a finger would produce is
 * handed in here instead. Nothing in the app sets any of them.
 */
object HarnessHooks {
    @JvmField var section: String? = null
    @JvmField var selectedShortIds: List<String> = emptyList()
    @JvmField var scrollChatToEnd: Boolean = false
    /** The section a render should open on, so every page can be drawn without a tap. */
    @JvmField var renderSection: String? = null
    /** The episode a render should open, so the scenes page can be drawn without a tap. */
    /** A message a render should show with a reaction on it, so the badge can be drawn. */
    @JvmField var renderReactionFor: String? = null
    /** A message a render should be answering, so the reply strip can be drawn. */
    @JvmField var renderReplyToId: String? = null
    /** How far a render should draw the reply swipe: 0 is at rest, 1 is at the trigger. */
    @JvmField var renderSwipeProgress: Float = 0f
    /** The message a render should draw mid-swipe, so the reply arrow can be photographed. */
    @JvmField var renderSwipeFor: String? = null
    /** A render opens the media library, which otherwise needs a finger on her photo. */
    @JvmField var renderMediaOpen: Boolean = false
    // How many library items start picked, so a render can show the strip with delete on it.
    @JvmField var renderMediaSelected: Int = 0
    // A proof thumbnail in place of a decoder a still cannot run.
    @JvmField var renderMediaThumbs: Boolean = false
    // Opens the library's preview on the first item, so a still can show it.
    @JvmField var renderMediaPreview: Boolean = false
    // Opens the preview on the first item of this kind (IMAGE, VIDEO, FILE, LINK).
    @JvmField var renderMediaPreviewKind: String = ""
    // Opens the delete confirmation from the library, for a still of that step.
    @JvmField var renderMediaConfirm: Boolean = false
    // A still is one frame: the open animation would still be at its start, so it is
    // skipped and the page is drawn at rest.
    @JvmField var renderStatic: Boolean = false
    /** A render fixes the connection dot: true online, false offline, null the real state. */
    @JvmField var renderConnectionOnline: Boolean? = null
    @JvmField var renderLastSeenAt: Long? = null
    // Experiment: every bubble a light rectangle (Instinct's chat), off by default.
    @JvmField var rectBubbles: Boolean = false
    // Opens one of the chat's two menus, for a still of it.
    @JvmField var renderHeaderMenu: Boolean = false
    // Opens the pages menu (the three pages), for a still of it.
    @JvmField var renderPagesMenu: Boolean = false
    // Draws the composer while a voice note is being recorded, for a still of that bar.
    @JvmField var renderRecording: Boolean = false
    /** رندر لشريط التسجيل وهو مقفول (فيه إرسال). */
    /** رندر لشريط التسجيل بعد ما وقف (فيه إرسال وإلغاء). */
    @JvmField var renderVoicePending: Boolean = false
    @JvmField var renderAttachMenu: Boolean = false
    /** A render opens the topics page, the way the menu does. */
    @JvmField var renderTopicsOpen: Boolean = false
    /** A render opens the memory page. */
    @JvmField var renderMemoryOpen: Boolean = false
    @JvmField var renderRemindersOpen: Boolean = false
    /** A render opens the connections page. */
    @JvmField var renderConnectionsOpen: Boolean = false
    @JvmField var renderSecurityOpen: Boolean = false
    /** A render opens the settings sheet. */
    @JvmField var renderSettingsOpen: Boolean = false
    /** A render opens the chat's search box. */
    @JvmField var renderSearchOpen: Boolean = false
    /** What the render's search box already holds. */
    @JvmField var renderSearchQuery: String = ""
    /** A render draws the four circles of the chat held down, so the press can be seen. */
    @JvmField var renderCirclesPressed: Boolean = false
    /** A render opens the clear-chat confirmation. */
    @JvmField var renderClearConfirm: Boolean = false
    /** A render opens this message's own menu, the way a long press would. */
    @JvmField var renderBubbleMenuFor: String? = null
    /** A render starts with these messages picked. */
    @JvmField var renderSelectedIds: List<String> = emptyList()
    /** A render opens this topic, the way a tap on its root would. */
    @JvmField var renderOpenTopicId: String? = null
    /** A render opens this picture full screen, the way a tap on it would. */
    @JvmField var renderPhotoViewerPath: String? = null
    /** A render starts the composer with this draft already typed. */
    @JvmField var renderComposerDraft: String? = null
    /** The bars a render draws for a voice note, since a still cannot decode the file. */
    @JvmField var renderVoicePeaks: List<Float> = emptyList()
}
