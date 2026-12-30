package com.manzouma.app.data

import androidx.core.content.edit
import android.content.Context

/**
 * The names he gave his topics (Ahmed, بند ٤٢). A topic is its first message until he names
 * it; after that the name is what the list and the thread's header say, and it survives a
 * restart because it lives in the app's own storage.
 */
object TopicNames {

    private const val PREFS = "manzouma_topic_names"

    fun load(context: Context): Map<String, String> = runCatching {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.all.mapNotNull { (key, value) ->
            val name = value as? String
            if (name.isNullOrBlank()) null else key to name
        }.toMap()
    }.getOrDefault(emptyMap())

    fun rename(context: Context, topicId: String, name: String) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                prefs.edit {
                remove(topicId)
            }
            } else {
                prefs.edit {
                putString(topicId, trimmed)
            }
            }
        }
        .onFailure { android.util.Log.w("Manzouma", "TopicNames.kt:rename failed", it) }
    }
}
