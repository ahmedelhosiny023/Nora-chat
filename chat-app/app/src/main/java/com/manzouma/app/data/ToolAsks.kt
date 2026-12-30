package com.manzouma.app.data

/**
 * The tools, in language: what she has, and taking one away.
 *
 * Adding a tool is a bigger job — the tool has to exist on the machine, be called once and
 * answer for real before it counts — so that lives with the runner. Listing and removing are
 * here, because he asked for removal to be as easy as adding.
 */
object ToolAsks {

    private val LIST_CUES = listOf(
        "شو الأدوات", "شو عندك أدوات", "أي أدوات", "ايه الأدوات",
        "الأدوات اللي عندك", "what tools"
    )
    private val REMOVE_CUES = listOf(
        "شيلي أداة", "احذفي أداة", "شيل أداة", "امسحي أداة", "remove tool", "delete tool"
    )

    /** He wants the list of what she can call. */
    fun asksForList(text: String): Boolean {
        val lowered = text.lowercase()
        return LIST_CUES.any { lowered.contains(it) }
    }

    private val ADD_CUES = listOf(
        "ضيفي أداة", "ضيف أداة", "أضيفي أداة", "ضيفيلي أداة", "add a tool", "add tool"
    )

    /**
     * The list as he reads it: what the phone does itself, what the pages are, what runs on
     * the machine, and what he added.
     *
     * Grouped by where it runs, because "can this happen now?" is the question the list is
     * really answering. A tool with no group yet still appears — it is in the registry, so
     * hiding it would be the same lie as advertising one that cannot run.
     */
    fun listLines(tools: List<ToolSpec>, language: AppLanguage): String {
        if (tools.isEmpty()) {
            return BiText("ما عندي أدوات مسجلة.", "I have no tools registered.").get(language)
        }
        val groups = listOf(
            Triple(BiText("على التلفون", "On the phone"), ToolKind.PHONE, ""),
            Triple(BiText("صفحات بتفتحها", "Pages she opens"), ToolKind.SCREEN, ""),
            Triple(BiText("على المشغّل", "On the machine"), ToolKind.RUNNER, ""),
            Triple(BiText("أدوات ضفتها", "Tools you added"), ToolKind.API, "")
        )
        val sections = groups.mapNotNull { (label, kind, _) ->
            val own = tools.filter { it.kind == kind }
            if (own.isEmpty()) return@mapNotNull null
            label.get(language) + ":\n" + own.joinToString("\n") { "• " + it.title }
        }
        return sections.joinToString("\n\n")
    }

    private val INSTALL_CUES = listOf(
        "نزّلي أداة", "نزلّي أداة", "نزلي أداة", "ثبّتي أداة", "ثبتي أداة",
        "download the tool", "install the tool"
    )

    /** What he wants fetched from GitHub, or null. «نزّلي أداة owner/repo». */
    fun installTarget(text: String): String? {
        val lowered = text.lowercase()
        val cue = INSTALL_CUES.firstOrNull { lowered.contains(it) } ?: return null
        val rest = text.substringAfter(cue, "").trim().trimStart(':', '،', ' ', '-')
        return rest.takeIf { it.isNotBlank() }
    }

    /** What he wants added, or null when he did not ask to add a tool. */
    fun addTarget(text: String): String? {
        val lowered = text.lowercase()
        val cue = ADD_CUES.firstOrNull { lowered.contains(it) } ?: return null
        val rest = text.substringAfter(cue, "").trim().trimStart(':', '،', ' ', '-')
        return rest.takeIf { it.isNotBlank() }
    }

    /** The tool he wants removed, or null when he did not ask to remove one. */
    fun removeTarget(text: String): String? {
        val lowered = text.lowercase()
        val cue = REMOVE_CUES.firstOrNull { lowered.contains(it) } ?: return null
        var rest = text.substringAfter(cue, "").trim()
        rest = rest.trimStart(':', '،', ' ', '-')
        for (prefix in listOf("اللي اسمها", "اسمها", "بتاعة", "من")) {
            if (rest.startsWith(prefix)) rest = rest.removePrefix(prefix).trim()
        }
        return rest.takeIf { it.isNotBlank() }
    }

    /** The tool a name points at, when it points at exactly one. */
    fun find(tools: List<ToolSpec>, name: String): ToolSpec? {
        val needle = name.trim().lowercase()
        if (needle.isBlank()) return null
        return tools.firstOrNull { it.id.lowercase() == needle }
            ?: tools.firstOrNull { it.title.trim() == name.trim() }
            ?: tools.filter {
                it.id.lowercase().contains(needle) ||
                    it.title.lowercase().contains(needle) ||
                    it.about.lowercase().contains(needle)
            }.singleOrNull()
    }
}
