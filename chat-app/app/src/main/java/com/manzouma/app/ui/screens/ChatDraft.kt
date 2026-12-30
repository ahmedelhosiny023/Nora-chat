package com.manzouma.app.ui.screens

import android.content.SharedPreferences
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.edit

/**
 * The draft: what he typed is kept in the app's own storage, so closing the chat or the app
 * and coming back does not lose it (Ahmed، ١٤ ديسمبر).
 *
 * الحقل بقى TextFieldState (الشكل القديم deprecated)، والقيمة لسه في [text] عشان كل منطق
 * الإرسال والميك والعدّاد يفضل زي ما هو. الاتنين متزامنين في الاتجاهين من غير ما يلفّوا على
 * بعض (ترحيل، ١٥ ديسمبر).
 */
internal class ChatDraft(
    val text: MutableState<String>,
    val state: TextFieldState
)

@Composable
internal fun rememberChatDraft(prefs: SharedPreferences, initial: String): ChatDraft {
    val text = remember { mutableStateOf(initial) }
    val state = rememberTextFieldState(initial)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect { typed ->
                val capped = typed.take(MAX_MESSAGE_LENGTH)
                if (capped.length != typed.length) {
                    state.setTextAndPlaceCursorAtEnd(capped)
                }
                if (text.value != capped) text.value = capped
            }
    }
    LaunchedEffect(text.value) {
        if (text.value != state.text.toString()) {
            state.setTextAndPlaceCursorAtEnd(text.value)
        }
    }
    LaunchedEffect(text.value) {
        // Guarded: a preferences implementation that cannot write must never take the page
        // down with it (the off-device renderer is one).
        runCatching {
            prefs.edit { putString("draft", text.value) }
        }.onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:ChatPanel failed", it) }
    }
    return remember(text, state) { ChatDraft(text, state) }
}
