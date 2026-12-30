package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One step's answer becomes the next step's input, without anyone copying it. */
class ChainTest {

    @Test
    fun thePreviousAnswerGoesIntoTheNextPrompt() {
        val filled = Chain.fill("حسّن الكود ده:\n{input}", "fun main() {}")
        assertTrue(filled.contains("fun main() {}"))
        assertTrue(filled.startsWith("حسّن الكود"))
        // No placeholder: the answer is appended rather than lost.
        val appended = Chain.fill("راجع الكود", "fun main() {}")
        assertTrue(appended.contains("fun main() {}"))
    }

    @Test
    fun aChainThatCannotRunSaysWhy() {
        assertNull("ask → write → build is runnable", Chain.why(
            Chain.Plan(listOf(Chain.Step.Ask("x"), Chain.Step.Write("a.kt"), Chain.Step.Build))
        ))
        assertTrue(Chain.why(Chain.Plan(emptyList()))!!.ar.contains("ما في خطوات"))
        assertTrue(
            Chain.why(Chain.Plan(listOf(Chain.Step.Write("a.kt"))))!!.ar.contains("أول خطوة")
        )
        assertTrue(
            Chain.why(Chain.Plan(listOf(Chain.Step.Ask("x"))))!!.ar.contains("ما بتعمل شي")
        )
    }

    @Test
    fun aPlanCountsWhatItWillDo() {
        val plan = Chain.Plan(
            listOf(Chain.Step.Ask("a"), Chain.Step.Write("f.kt"), Chain.Step.Zip, Chain.Step.Build)
        )
        assertEquals(1, plan.asks)
        assertEquals(1, plan.writes)
        assertEquals(1, plan.builds)
        assertTrue(Chain.valid(plan))
    }

    @Test
    fun theCodeIsTakenOutOfTheProseAroundIt() {
        val answer = """
            هيدا الكود:
            ```kotlin
            fun main() {
                println("hi")
            }
            ```
            وجرّبه.
        """.trimIndent()
        val code = Chain.codeOf(answer)
        assertTrue(code.startsWith("fun main()"))
        assertTrue("no fences in the file", !code.contains("```"))
        assertTrue("no prose either", !code.contains("جرّبه"))
        assertEquals("plain text passes through", "fun x() {}", Chain.codeOf("fun x() {}"))
    }

    @Test
    fun theModelsAreNamedNotHardcoded() {
        assertTrue(Chain.Model.MAIN.wire.endsWith(":free"))
        assertTrue(Chain.Model.VISION.wire.endsWith(":free"))
        assertTrue("the safety seat is the free router", Chain.Model.SAFETY.wire == "openrouter/free")
        assertTrue("ask → preview does something", Chain.valid(Chain.Plan(listOf(Chain.Step.Ask("x"), Chain.Step.Preview))))
    }
}
