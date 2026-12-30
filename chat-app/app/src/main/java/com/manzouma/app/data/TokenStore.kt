package com.manzouma.app.data

import android.content.Context
import java.io.File

/**
 * The app's token, saved on this phone and nowhere else.
 *
 * It is sealed with the same key the thread and her persona use: AES-256-GCM under a key
 * that never leaves the Android keystore. It is never logged, never put into an exception
 * message and never written to a file that leaves the app's own folder. A keystore that
 * cannot seal it means the token is not saved at all, rather than saved in the clear.
 */
class TokenStore(context: Context) {

    private val folder = File(context.applicationContext.filesDir, "auth").apply { mkdirs() }
    private val file = File(folder, "token.bin")

    /** The saved token, or empty when there is none. */
    fun read(): String {
        if (!file.isFile) return ""
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return ""
        if (bytes.isEmpty()) return ""
        val plain = runCatching {
            if (NoraCipher.isSealed(bytes)) NoraCipher.open(bytes) else bytes
        }.getOrNull() ?: return ""
        return String(plain, Charsets.UTF_8).trim()
    }

    /** Saves the token, or says plainly that it could not. */
    fun save(token: String): Boolean {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return clear()
        // Rename replaces the old file in one step, so a write that dies half way leaves the
        // previous token in place instead of an empty one.
        return AtomicFile.write(file) { NoraCipher.seal(trimmed.toByteArray(Charsets.UTF_8)) }
    }

    fun clear(): Boolean = runCatching { !file.exists() || file.delete() }.getOrDefault(false)
}
