package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.BuildConfig

/**
 * Where the server lives and the one token the app proves itself with.
 *
 * The token is not baked into the app: it is asked for once, on the first run, and saved on
 * the phone (see [TokenStore]). A build that carries one anyway still works, because a saved
 * token wins and an unsaved one falls back to what the build injected.
 */
object AppConfig {

    const val BASE_URL: String = "https://nora-ai.noraassistant90.workers.dev"

    /** A test points this at its own stub; the app itself never sets it. */
    @Volatile
    private var baseUrlOverride: String? = null

    /** Where the server lives now: the real one, or the stub a test is holding. */
    val baseUrl: String get() = baseUrlOverride ?: BASE_URL

    /** The token in hand: what was saved on this phone, or what the build carried. */
    @Volatile
    private var token: String = BuildConfig.NORA_APP_TOKEN

    val APP_TOKEN: String get() = token

    val isConfigured: Boolean get() = token.isNotBlank()

    /** Reads the saved token once, at start. */
    fun load(context: Context) {
        val saved = TokenStore(context).read()
        if (saved.isNotBlank()) token = saved
    }

    /** Saves the token on the phone and uses it from this moment on. */
    fun saveToken(context: Context, value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        if (!TokenStore(context).save(trimmed)) return false
        token = trimmed
        return true
    }

    /**
     * Tests only: a stub server's address and a token, without the phone's keychain.
     *
     * The address and the token are the two things a test cannot arrange for itself, so they
     * are set here instead of by patching this file before a build.
     */
    internal fun forTest(baseUrl: String, token: String) {
        baseUrlOverride = baseUrl
        this.token = token
    }

    const val CONNECT_TIMEOUT_MS: Int = 15_000
    const val READ_TIMEOUT_MS: Int = 60_000
}
