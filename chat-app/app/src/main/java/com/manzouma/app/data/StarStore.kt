package com.manzouma.app.data

import android.content.Context
import androidx.core.content.edit

/**
 * الرسايل المعلّمة بنجمة: مجموعة معرّفات في preferences التطبيق.
 *
 * It lives apart from the thread on purpose: starring a message changes nothing about the
 * message itself, so it never touches `chat.jsonl` and never goes up to the cloud. A star
 * that is lost with the device is a star he can put back with one press.
 */
object StarStore {

    private const val PREFS = "chat_stars"
    private const val KEY = "ids"

    fun load(context: Context): Set<String> =
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(KEY, emptySet())?.toSet().orEmpty()
        }.getOrDefault(emptySet())

    /** The set after the press: on if it was off, off if it was on. */
    fun toggle(context: Context, id: String): Set<String> {
        val next = load(context).let { if (id in it) it - id else it + id }
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit { putStringSet(KEY, next) }
        }.onFailure {
            android.util.Log.w("Manzouma", "StarStore.kt: the star was not saved", it)
        }
        return next
    }
}
