package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The vault's crypto, checked without a phone: a password derives the same key twice, a
 * sealed secret opens with it and with nothing else, and a wrong password cannot pass.
 */
class VaultStoreTest {

    private val salt = ByteArray(16) { it.toByte() }

    @Test
    fun `the same password and salt always derive the same key`() {
        val a = VaultStore.derive("correct horse battery", salt)
        val b = VaultStore.derive("correct horse battery", salt)
        assertEquals(a.encoded.toList(), b.encoded.toList())
        assertEquals(32, a.encoded.size)
    }

    @Test
    fun `a different salt or password derives a different key`() {
        val base = VaultStore.derive("correct horse battery", salt).encoded.toList()
        assertNotEquals(base, VaultStore.derive("correct horse battery", ByteArray(16) { 7 }).encoded.toList())
        assertNotEquals(base, VaultStore.derive("correct horse batterY", salt).encoded.toList())
    }

    @Test
    fun `a sealed secret opens with its own key and not with another`() {
        val key = VaultStore.derive("correct horse battery", salt)
        val iv = VaultStore.freshIv()
        val sealed = VaultStore.seal("sk-live-123", key, iv)
        assertEquals("sk-live-123", VaultStore.open(VaultStore.b64(iv) + ":" + sealed, key))
        val other = VaultStore.derive("something else entirely", salt)
        assertFalse(runCatching { VaultStore.open(VaultStore.b64(iv) + ":" + sealed, other) }.isSuccess)
    }

    @Test
    fun `a tampered byte fails instead of opening into something else`() {
        val key = VaultStore.derive("correct horse battery", salt)
        val iv = VaultStore.freshIv()
        val sealed = VaultStore.seal("amount=100", key, iv)
        val bytes = VaultStore.unB64(sealed)
        bytes[0] = (bytes[0] + 1).toByte()
        assertFalse(runCatching {
            VaultStore.open(VaultStore.b64(iv) + ":" + VaultStore.b64(bytes), key)
        }.isSuccess)
    }

    @Test
    fun `a pattern needs four dots, each once, each on the grid`() {
        assertTrue(VaultStore.validPattern(listOf(0, 1, 2, 5)))
        assertTrue(VaultStore.validPattern(listOf(6, 3, 0, 1, 2, 5, 8)))
        assertFalse("three dots accepted", VaultStore.validPattern(listOf(0, 1, 2)))
        assertFalse("an empty pattern accepted", VaultStore.validPattern(emptyList()))
        assertFalse("a repeated dot accepted", VaultStore.validPattern(listOf(0, 1, 1, 2)))
        assertFalse("a dot off the grid accepted", VaultStore.validPattern(listOf(0, 1, 2, 9)))
    }

    @Test
    fun `the same pattern always reads as the same phrase`() {
        assertEquals("0-1-2-5", VaultStore.patternOf(listOf(0, 1, 2, 5)))
        assertNotEquals(
            VaultStore.patternOf(listOf(0, 1, 2, 5)),
            VaultStore.patternOf(listOf(0, 1, 5, 2))
        )
    }

    @Test
    fun `a key made from a pattern opens only that pattern's secrets`() {
        val good = VaultStore.derive(VaultStore.patternOf(listOf(0, 1, 2, 5)), salt)
        val wrong = VaultStore.derive(VaultStore.patternOf(listOf(0, 1, 2, 6)), salt)
        val iv = VaultStore.freshIv()
        val sealed = VaultStore.seal("secret", good, iv)
        assertEquals("secret", VaultStore.open(VaultStore.b64(iv) + ":" + sealed, good))
        assertFalse(runCatching {
            VaultStore.open(VaultStore.b64(iv) + ":" + sealed, wrong)
        }.isSuccess)
    }
}
