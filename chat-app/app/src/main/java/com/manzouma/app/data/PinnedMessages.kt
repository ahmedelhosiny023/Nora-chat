package com.manzouma.app.data

import androidx.core.content.edit
import android.content.Context

/**
 * The messages he pinned (Ahmed, المرحلة ٤ بند ٢): a mark on the message and a strip of
 * pins over the thread, with the way to unpin from the strip itself.
 */
object PinnedMessages {

    private const val PREFS = "manzouma_pins"
    private const val KEY = "ids"

    fun load(context: Context): List<String> = runCatching {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet()).orEmpty().toList()
    }.onFailure {
        android.util.Log.w("Manzouma", "PinnedMessages.kt: the pins could not be read", it)
    }.getOrDefault(emptyList())

    /** Returns true when the message is pinned after the toggle. */
    fun toggle(context: Context, id: String): Boolean {
        val current = load(context).toMutableSet()
        val pinned = if (!current.add(id)) {
            current.remove(id)
            false
        } else {
            true
        }
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit {
                putStringSet(KEY, current)
            }
        }
        .onFailure { android.util.Log.w("Manzouma", "PinnedMessages.kt:toggle failed", it) }
        return pinned
    }
}
