package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Nothing is written down unless he asked for it.
 *
 * His sentence that found this: "تعرفي تترجمي" - a question about her own ability - answered
 * "حفظت عندك إنك بتعرفي تترجمي": a fact he never asked to keep, about the wrong subject.
 */
class MemoryRulesTest {

    @Test
    fun aQuestionAboutHerAbilitiesIsNeverSaved() {
        assertEquals(emptyList<String>(), MemoryRules.accepted("تعرفي تترجمي", listOf("بيعرف يترجم")))
        assertEquals(emptyList<String>(), MemoryRules.accepted("عايز اصلح اخطاء في التطبيق", listOf("عايز يصلح أخطاء التطبيق")))
        assertEquals(emptyList<String>(), MemoryRules.accepted("هاي نورا", listOf("بيحب القهوة")))
    }

    @Test
    fun anAskToSaveIsHonoured() {
        val kept = MemoryRules.accepted("احفظي إن الدكتور شريف كل يوم ثلاثاء", listOf("الدكتور شريف كل يوم ثلاثاء"))
        assertEquals(listOf("الدكتور شريف كل يوم ثلاثاء"), kept)
        assertTrue(MemoryRules.askedToSave("احفظي ده"))
        assertTrue(MemoryRules.askedToSave("remember this: the wifi is nora"))
    }

    @Test
    fun theAskMustBeThereForTheFactToCount() {
        assertFalse(MemoryRules.askedToSave("تعرفي تترجمي"))
        assertEquals(emptyList<String>(), MemoryRules.accepted("تعرفي تترجمي", listOf("x y z")))
    }

    @Test
    fun aFactTooThinToKeepIsDropped() {
        assertEquals(emptyList<String>(), MemoryRules.accepted("احفظي", listOf("اب")))
    }
}
