package com.manzouma.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the worker has refused the token the app is holding.
 *
 * A refused token means the app cannot do anything useful, so the step that asks for it
 * comes back instead of leaving him on a screen that only fails. Nothing here holds the
 * token itself: that stays in [TokenStore].
 */
object AuthState {

    /** True when the worker answered 401 or 403 to the token in hand. */
    var rejected by mutableStateOf(false)

    fun tokenRefused() {
        rejected = true
    }

    fun accepted() {
        rejected = false
    }
}
