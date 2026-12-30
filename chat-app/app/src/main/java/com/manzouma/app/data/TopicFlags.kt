package com.manzouma.app.data

import androidx.core.content.edit
import android.content.Context

/**
 * What he did with a topic: pinned to the top of the list, archived out of it, or muted
 * (Ahmed, بند ٨٠). Kept in the app's own storage, so it survives a restart.
 */
object TopicFlags {

    private const val PREFS = "manzouma_topic_flags"

    data class Flags(
        val pinned: Set<String> = emptySet(),
        val archived: Set<String> = emptySet(),
        val muted: Set<String> = emptySet()
    )

    fun load(context: Context): Flags = runCatching {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        Flags(
            pinned = prefs.getStringSet("pinned", emptySet()).orEmpty(),
            archived = prefs.getStringSet("archived", emptySet()).orEmpty(),
            muted = prefs.getStringSet("muted", emptySet()).orEmpty()
        )
    }.getOrDefault(Flags())

    fun toggle(context: Context, kind: String, topicId: String): Flags {
        val current = load(context)
        val set = when (kind) {
            "pinned" -> current.pinned
            "archived" -> current.archived
            else -> current.muted
        }.toMutableSet()
        if (!set.add(topicId)) set.remove(topicId)
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit {
                putStringSet(kind, set)
            }
        }
        .onFailure { android.util.Log.w("Manzouma", "TopicFlags.kt:toggle failed", it) }
        return load(context)
    }
}
