package com.manzouma.app.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What kind of message it is, decided before anything else happens.
 *
 * His cases, one by one: "؟؟؟؟؟" after a failure is a reaction, not a record question;
 * "تعرفي تترجمي" is a question about her, not a fact to save; "عايز أصلح كذا" is a request to
 * do something; "محرك الصوت عندك" is a complaint about the voice.
 */
class IntentTest {

    @Test
    fun hisOwnMessagesAreReadAsHeMeantThem() {
        assertEquals(Intent.OTHER, Intents.of("؟؟؟؟؟", hasHistory = true))
        assertEquals(Intent.QUESTION, Intents.of("تعرفي تترجمي", hasHistory = true))
        assertEquals(Intent.ACTION, Intents.of("عايز اصلح اخطاء في التطبيق", hasHistory = true))
        assertEquals(Intent.COMPLAINT, Intents.of("الارسال بيفشل ليه", hasHistory = true))
        assertEquals(Intent.GREETING, Intents.of("هاي نورا", hasHistory = false))
    }

    @Test
    fun punctuationAndEmojiAreNeverARecordQuestion() {
        assertFalse(Intents.of("؟؟؟؟؟", true).mayNeedLookup)
        assertFalse(Intents.of("🙂", true).mayNeedLookup)
        assertFalse(Intents.of("...", true).mayNeedLookup)
    }

    @Test
    fun aQuestionMayLookAndAComplaintMayNot() {
        assertTrue(Intents.of("فين سجلت رقم الجواز؟", true).mayNeedLookup)
        assertFalse(Intents.of("مش شغال خالص", true).mayNeedLookup)
        assertFalse(Intents.of("احفظي إن الدكتور يوم الثلاثاء", true).mayNeedLookup)
    }

    @Test
    fun aSkillIsChosenByItsTriggers() {
        val skill = Skill(
            name = "بحيرة",
            triggers = listOf("صورة بحر"),
            command = "python3",
            args = listOf("sea.py")
        )
        assertEquals(skill, Skills.match("عايز صورة بحر هادي وقت غروب", listOf(skill)))
        assertNull(Skills.match("تعرفي تترجمي", listOf(skill)))
    }

    @Test
    fun aRoutineIsWorthWritingAfterTheSecondTime() {
        assertFalse(Skills.worthLearning(1))
        assertTrue(Skills.worthLearning(2))
    }
}
