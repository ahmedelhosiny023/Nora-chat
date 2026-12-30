package com.manzouma.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.manzouma.app.net.NoraApi
import org.json.JSONObject
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PublicKey
import java.security.interfaces.RSAPublicKey
import java.math.BigInteger
import javax.crypto.Cipher

/**
 * The vault's phone side: a keypair that never leaves the keystore, and the routes that use it.
 *
 * The rule he set: a password is typed once on the worker's own page, never in the chat and
 * never shown in the chat. The phone generates an RSA keypair on first use, keeps the private
 * half sealed by the Android keystore, and sends only the public half. Everything the worker
 * stores is encrypted to that public key, so a copy of the worker's database opens nothing.
 */
object VaultClient {

    private const val ALIAS = "nora_vault_rsa"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"

    /** The phone's keypair, made once and kept by the keystore. */
    fun keyPair(): KeyPair {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.PrivateKeyEntry)?.let { entry ->
            return KeyPair(entry.certificate.publicKey, entry.privateKey)
        }
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, KEYSTORE)
        generator.initialize(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(2048)
                .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
                .build()
        )
        return generator.generateKeyPair()
    }

    /** The public half as a JWK, which is all the worker ever gets. */
    fun publicJwk(): JSONObject = jwkOf(keyPair().public)

    /** Pure: an RSA public key as {kty:RSA, n, e}, base64url without padding. */
    fun jwkOf(public: PublicKey): JSONObject {
        val rsa = public as RSAPublicKey
        return JSONObject().apply {
            put("kty", "RSA")
            put("n", b64url(rsa.modulus))
            put("e", b64url(rsa.publicExponent))
            put("alg", "RSA-OAEP-256")
            put("use", "enc")
        }
    }

    fun b64url(value: BigInteger): String =
        Base64.encodeToString(value.toByteArray().dropWhile { it == 0.toByte() }.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    /**
     * Asks the worker for a secure page. Answers the id and the URL she posts; null when the
     * worker could not make one, which is said plainly instead of posting a dead link.
     */
    suspend fun request(label: String, kind: String): Pair<String, String>? {
        if (!AppConfig.isConfigured) return null
        val body = JSONObject().apply {
            put("jwk", publicJwk())
            put("label", label)
            put("kind", kind)
        }
        val reply = runCatching { NoraApi.post("/vault/request", body) }.getOrNull() ?: return null
        val id = reply.optString("request_id", "")
        val url = reply.optString("url", "")
        if (id.isBlank() || !url.startsWith("https://")) return null
        return id to url
    }

    /** A new password, made and stored by the worker, answered as the one-time copy link. */
    suspend fun generate(label: String): String? {
        if (!AppConfig.isConfigured) return null
        val body = JSONObject().apply {
            put("jwk", publicJwk())
            put("label", label)
        }
        val reply = runCatching { NoraApi.post("/vault/generate", body) }.getOrNull() ?: return null
        return reply.optString("copy_url", "").takeIf { it.startsWith("https://") }
    }

    /**
     * The worker's own copy: labels and kinds only, never a secret. This is the list that lets
     * a task run while the phone is locked or off, because the worker can open its own copy.
     */
    suspend fun secrets(): List<JSONObject> {
        if (!AppConfig.isConfigured) return emptyList()
        val reply = runCatching { NoraApi.get("/vault/secrets") }.getOrNull() ?: return emptyList()
        val array = reply.optJSONArray("secrets") ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }

    /** Whether the worker can open its own copy at all (its key is set on the server). */
    suspend fun readableOnWorker(): Boolean {
        if (!AppConfig.isConfigured) return false
        val reply = runCatching { NoraApi.get("/vault/secrets") }.getOrNull() ?: return false
        return reply.optBoolean("readable_here", false)
    }

    /**
     * One secret, opened on the worker for one task. Every call is written to the audit list,
     * and the value is never put in a log or an outcome record.
     */
    suspend fun use(label: String, task: String): VaultUse {
        if (!AppConfig.isConfigured) return VaultUse(null, "offline")
        val body = JSONObject().apply {
            put("label", label)
            put("task", task)
        }
        val reply = runCatching { NoraApi.post("/vault/use", body) }.getOrNull()
            ?: return VaultUse(null, "offline")
        if (reply.optBoolean("ok", false)) {
            val value = reply.optString("value")
            return if (value.isNotBlank()) VaultUse(value, "") else VaultUse(null, "empty")
        }
        return VaultUse(null, reply.optString("error").ifBlank { "unknown" })
    }

    /**
     * Why a secret could not be used, in the two kinds that matter: something broke (the
     * password changed, the login failed, the stored copy will not open) or the server's key is
     * not set up. A broken credential is fixed by asking him once more; a missing key is not his.
     */
    data class VaultUse(val value: String?, val reason: String) {
        val broken: Boolean
            get() = reason == "cannot_open" || reason == "not_found" || reason == "bad_ciphertext"
        val needsSetup: Boolean
            get() = reason == "vault_key_missing"
    }

    /** Removes one saved secret. The record of its uses stays, because history is not editable. */
    suspend fun remove(label: String): Boolean {
        if (!AppConfig.isConfigured) return false
        val body = JSONObject().apply { put("label", label) }
        val reply = runCatching { NoraApi.post("/vault/remove", body) }.getOrNull() ?: return false
        return reply.optBoolean("ok", false)
    }

    /** What was used, when, for which task, and whether it worked. */
    suspend fun audit(): List<JSONObject> {
        if (!AppConfig.isConfigured) return emptyList()
        val reply = runCatching { NoraApi.get("/vault/audit") }.getOrNull() ?: return emptyList()
        val array = reply.optJSONArray("uses") ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }

    /** What the worker holds: ciphertext, which only this phone's private key opens. */
    suspend fun items(): List<JSONObject> {
        if (!AppConfig.isConfigured) return emptyList()
        val reply = runCatching { NoraApi.get("/vault/items") }.getOrNull() ?: return emptyList()
        val array = reply.optJSONArray("items") ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }

    /** One stored secret, decrypted on the phone. Null when the ciphertext is not ours. */
    fun decrypt(cipherBase64: String): String? {
        val private = keyPair().private
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, private)
            val raw = Base64.decode(cipherBase64, Base64.DEFAULT)
            String(cipher.doFinal(raw), Charsets.UTF_8)
        }.getOrNull()
    }
}
