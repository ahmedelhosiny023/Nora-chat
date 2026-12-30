package com.manzouma.app.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** A failed send always says why, and always keeps its retry. */
class SendFailureTest {

    @Test
    fun eachFailureIsNamed() {
        val noKey = SendFailure.reason(IOException("No server configured"))
        assertTrue(noKey, noKey.contains("مفيش مفتاح"))

        val refused = SendFailure.reason(IOException("HTTP 401 Unauthorized"))
        assertTrue(refused, refused.contains("رفض المفتاح"))

        val offline = SendFailure.reason(IOException("Unable to resolve host"))
        assertTrue(offline, offline.contains("مفيش اتصال"))

        val slow = SendFailure.reason(IOException("timeout"))
        assertTrue(slow, slow.contains("وقت أطول"))

        val unknown = SendFailure.reason(RuntimeException(""))
        assertTrue(unknown, unknown.contains("مش معروف"))
    }

    /**
     * The four that used to come out as one unknown sentence. He saw the fourth one on his
     * own screen for nine hours: «حصل خطأ في الإرسال» told him nothing he could act on.
     */
    @Test
    fun theFourThatUsedToBeOneSentenceAreNamed() {
        val busy = SendFailure.reason(IOException("HTTP 409"))
        assertTrue(busy, busy.contains("لسه بيعالج"))

        val tooBig = SendFailure.reason(IOException("HTTP 413"))
        assertTrue(tooBig, tooBig.contains("أكبر من المسموح"))

        val throttled = SendFailure.reason(IOException("HTTP 429"))
        assertTrue(throttled, throttled.contains("مشغول"))

        val local = SendFailure.reason(IOException("attachment too large: 9000000"))
        assertTrue(local, local.contains("أكبر من المسموح"))
    }

    /** A reason is a fact, never a sentence in her voice and never a code. */
    @Test
    fun aReasonIsShortPlainArabicWithNoCode() {
        listOf(
            IOException("No server configured"),
            IOException("HTTP 500"),
            RuntimeException("weird")
        ).forEach { error ->
            val reason = SendFailure.reason(error)
            assertTrue("plain Arabic: $reason", reason.isNotBlank())
            assertTrue("no digits or codes: $reason", reason.none { it.isDigit() })
            assertTrue("no latin letters: $reason", reason.none { it in 'a'..'z' || it in 'A'..'Z' })
        }
    }
}
