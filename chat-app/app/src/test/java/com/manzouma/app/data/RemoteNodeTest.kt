package com.manzouma.app.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The connection test has to fail cleanly and say why. No machine is connected, so every
 * case here is a real refusal that names the step that stopped it.
 */
class RemoteNodeTest {

    @Test
    fun `an empty address says so before any request`() {
        val said = RemoteNode.checkWithoutNetwork("", "key")
        assertTrue(said != null && said.ar.contains("عنوان"))
    }

    @Test
    fun `an address without a scheme is refused before any request`() {
        val said = RemoteNode.checkWithoutNetwork("192.168.1.20:8080", "key")
        assertTrue(said != null && said.ar.contains("http"))
    }

    @Test
    fun `a missing key is refused`() {
        val said = RemoteNode.checkWithoutNetwork("http://192.168.1.20:8080", "")
        assertTrue(said != null && said.ar.contains("مفتاح"))
    }

    @Test
    fun `a good address and key go on to the real request`() {
        assertNull(RemoteNode.checkWithoutNetwork("http://192.168.1.20:8080", "k"))
    }

    @Test
    fun `an unreachable machine fails with the address in the words`() = runBlocking {
        // Port 9 refuses: the answer must name the address and say it did not reach it.
        val reached = RemoteNode.probe("http://127.0.0.1:9/health", "k")
        assertFalse(reached.ok)
        assertTrue(reached.said.ar.contains("127.0.0.1"))
    }
}
