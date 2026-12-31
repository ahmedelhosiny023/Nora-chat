package com.manzouma.app.data

import android.content.Context
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * The app's own vault: a pattern he draws, a key derived from it, and ciphertext.
 *
 * The shape he settled on, kept exactly: the server only ever holds ciphertext, the phone is
 * the only thing that decrypts, and nothing in here pays, sends or signs in — a payment still
 * stops for his word outside the vault.
 *
 * The pattern itself is never stored. What is stored is a salt, a sealed check value (so a
 * wrong pattern is refused instead of silently decrypting garbage), and the entries as
 * AES-256-GCM ciphertext under a key derived from the pattern with PBKDF2.
 *
 * The pattern belongs to the vault and to nothing else: it does not open the app, it does not
 * gate the app, and the app is fully usable without a vault ever being made. There is no
 * fingerprint anywhere: not for the app, and not for the vault.
 *
 * The derived key lives in memory only while the vault is open, and a copy of the files
 * without it is noise.
 */
class VaultStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("nora_vault", Context.MODE_PRIVATE)

    /** The key, while the vault is open. Null means locked. */
    @Volatile
    private var key: SecretKeySpec? = null

    val hasMaster: Boolean get() = prefs.contains(KEY_SALT)

    val isOpen: Boolean get() = key != null

    /**
     * Makes the vault for the first time, from a pattern he drew. A pattern with fewer than
     * four dots, or one that repeats a dot, is refused rather than accepted: it is the only
     * thing standing between his secrets and a copy of the files.
     */
    fun createWithPattern(pattern: List<Int>): Boolean {
        if (hasMaster) return false
        if (!validPattern(pattern)) return false
        val phrase = patternOf(pattern)
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = derive(phrase, salt)
        prefs.edit()
            .putString(KEY_SALT, b64(salt))
            .putString(KEY_CHECK, seal(CHECK_TEXT, derived, freshIv()))
            .apply()
        key = derived
        return true
    }

    /** Opens the vault with the pattern he drew. A wrong one is a plain false, never a crash. */
    fun unlockWithPattern(pattern: List<Int>): Boolean {
        if (!validPattern(pattern)) return false
        return openWith(patternOf(pattern))
    }

    private fun openWith(phrase: String): Boolean {
        val salt = prefs.getString(KEY_SALT, null)?.let { unB64(it) } ?: return false
        val check = prefs.getString(KEY_CHECK, null) ?: return false
        val derived = derive(phrase, salt)
        val opened = runCatching { open(check, derived) }.getOrNull()
        if (opened != CHECK_TEXT) return false
        key = derived
        return true
    }

    /** Closes the vault: the key leaves memory, and the ciphertext stays as it was. */
    fun lock() {
        key = null
    }

    /** One secret, sealed under the open key. False when the vault is locked. */
    fun put(name: String, secret: String): Boolean {
        val open = key ?: return false
        val iv = freshIv()
        val sealed = seal(secret, open, iv)
        val all = prefs.getString(KEY_ENTRIES, null)?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
            ?: org.json.JSONObject()
        all.put(name, b64(iv) + ":" + sealed)
        prefs.edit().putString(KEY_ENTRIES, all.toString()).apply()
        return true
    }

    /** One secret, opened. Null when the vault is locked or the name is unknown. */
    fun get(name: String): String? {
        val open = key ?: return null
        val all = prefs.getString(KEY_ENTRIES, null)?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: return null
        val packed = all.optString(name, "").takeIf { it.isNotBlank() } ?: return null
        return runCatching { open(packed, open) }.getOrNull()
    }

    fun names(): List<String> {
        val all = prefs.getString(KEY_ENTRIES, null)?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: return emptyList()
        return all.keys().asSequence().toList()
    }

    /** Forgets everything: the salt, the check and every entry. His word, not a tool. */
    fun forget() {
        key = null
        prefs.edit().clear().apply()
    }

    // --- the crypto, kept apart so it can be tested without a phone ---

    companion object {
        /** The shortest pattern the vault will take: four dots. */
        const val MIN_DOTS = 4
        private const val SALT_BYTES = 16
        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256
        private const val TAG_BITS = 128
        private const val CHECK_TEXT = "nora-vault-open"
        private const val KEY_SALT = "salt"
        private const val KEY_CHECK = "check"
        private const val KEY_ENTRIES = "entries"

        /** The pattern as one stable string: 3-1-7-9. The key is derived from this, nothing else. */
        fun patternOf(pattern: List<Int>): String = pattern.joinToString("-")

        /** A pattern is four dots or more, each drawn once, each on the 3x3 grid. */
        fun validPattern(pattern: List<Int>): Boolean =
            pattern.size >= MIN_DOTS &&
                pattern.distinct().size == pattern.size &&
                pattern.all { it in 0..8 }

        /** PBKDF2 over the pattern and the salt: the only thing the pattern is used for. */
        fun derive(password: String, salt: ByteArray): SecretKeySpec {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
            return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        }

        fun freshIv(): ByteArray = ByteArray(12).also { SecureRandom().nextBytes(it) }

        fun seal(plain: String, key: SecretKeySpec, iv: ByteArray): String {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            return b64(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
        }

        fun open(sealed: String, key: SecretKeySpec): String {
            val (ivPart, bodyPart) = sealed.split(":", limit = 2).let {
                if (it.size == 2) it[0] to it[1] else "" to it[0]
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = if (ivPart.isEmpty()) ByteArray(12) else unB64(ivPart)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            return String(cipher.doFinal(unB64(bodyPart)), Charsets.UTF_8)
        }

        fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

        fun unB64(text: String): ByteArray = Base64.getDecoder().decode(text)
    }
}
