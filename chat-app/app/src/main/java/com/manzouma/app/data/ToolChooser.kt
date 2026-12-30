package com.manzouma.app.data

import com.manzouma.app.chat.Intent

/**
 * Which tools travel with one message.
 *
 * His measurement (30 Dec): 172 tool descriptions were most of the request, and the same
 * question answered 2-3 seconds faster with ten of them. So the registry keeps every tool, and
 * only what travels per message shrinks.
 *
 * The risk is the obvious one - a tool that is not sent cannot be called - so the chooser is
 * generous: a core set that is always there, everything whose own words match the message, and
 * the intent's own family. The tests name the tools that must never be dropped for a message
 * that needs them.
 */
object ToolChooser {

    /** How many tool descriptions travel with one message. */
    const val LIMIT = 28

    /** The tools that are always described, because any message might need them. */
    /**
     * The tools that travel with every message, by their real ids. Exact ids, not fragments:
     * "call" as a substring also matched "calendar", which is how the first version let the
     * core set eat the list.
     */
    private val CORE = listOf(
        "memory_save", "memory_search", "remember", "reminder_set", "note_write",
        "document_make", "file_read", "image_make", "voice_note", "web_search", "page_open"
    )

    /** The words a message uses, normalized the way records are. */
    private fun words(text: String): List<String> =
        text.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .split(' ')
            .filter { it.length >= 3 }
            .distinct()

    /**
     * The tools to describe for this message: the core set by exact id, then the tools whose
     * own words actually contain a word of his, best match first, then the rest of the registry
     * in its own order until [limit]. Nothing is ever removed from the registry itself.
     *
     * Claude's review of the first version found the hole: broad words like "file" or "page"
     * could fill every slot before a real match was considered, so the tool the message needed
     * was dropped. Matching is now ranked, and the list is always filled.
     */
    fun choose(message: String, intent: Intent, all: List<ToolSpec>, limit: Int = LIMIT): List<ToolSpec> {
        if (all.size <= limit) return all
        val said = words(message).toSet()

        val core = all.filter { spec -> CORE.any { it.equals(spec.id, ignoreCase = true) } }

        val ranked = all.mapNotNull { spec ->
            val haystack = words(spec.id + " " + spec.title + " " + spec.about).toSet()
            val hits = said.count { word -> haystack.contains(word) }
            if (hits == 0) null else spec to hits
        }.sortedByDescending { it.second }.map { it.first }

        // A request to act is where a missing tool is felt, so it gets a wider net.
        val extra = if (intent == Intent.ACTION) all.filter { it.needs == ToolNeeds.NOTHING } else emptyList()

        return (core + ranked + extra + all).distinctBy { it.id }.take(limit)
    }
}
