package com.manzouma.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The one key the app's own files are written with.
 *
 * The key lives in the Android keystore, not in the app: it is generated on first use, it
 * never leaves the keystore, and a copy of the files without the phone's keystore is noise.
 * Every file is AES-256-GCM with a fresh 12-byte IV, so a wrong or tampered byte fails the
 * tag instead of decrypting into something else.
 *
 * The files on disk start with [MAGIC]; anything that does not is a file written before
 * this change and is read as it is, then rewritten encrypted the first time it is saved.
 */
object NoraCipher {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "nora_store_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128
    private const val IV_BYTES = 12
    private const val MAGIC = "NR1"

    fun isSealed(bytes: ByteArray): Boolean =
        bytes.size > MAGIC.length + IV_BYTES && String(bytes, 0, MAGIC.length) == MAGIC

    fun seal(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val sealed = cipher.doFinal(plain)
        return MAGIC.toByteArray(Charsets.US_ASCII) + iv + sealed
    }

    fun open(bytes: ByteArray): ByteArray {
        require(isSealed(bytes)) { "not a sealed file" }
        val iv = bytes.copyOfRange(MAGIC.length, MAGIC.length + IV_BYTES)
        val body = bytes.copyOfRange(MAGIC.length + IV_BYTES, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(body)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                // The chat has to open on its own: the key is bound to this phone and this
                // app, not to a fingerprint.
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }
}
