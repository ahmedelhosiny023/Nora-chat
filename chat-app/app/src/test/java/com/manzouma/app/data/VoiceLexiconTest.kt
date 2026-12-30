package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The lexicon, one line per thing he actually types.
 *
 * His correction, 30 Dec: «ادّيها قاموس كامل». A word added here is the whole change - the
 * reply path never needs touching.
 */
class VoiceLexiconTest {

    private fun wants(text: String) = VoiceLexicon.wantsVoiceReply(text)

    @Test
    fun hisOwnAsksAreVoice() {
        listOf(
            "عرفي نفسك بالصوت",
            "عرفي نفسك ب فویس",
            "قوليها بصوتك",
            "سمعيني",
            "احكيللي",
            "كلميني",
            "تكلمي معايا",
            "اتكلمي",
            "ابعتيهالي رسالة صوتية",
            "عايز تسجيل صوت",
            "بالفون",
            "عالفون",
            "بالمكالمة",
            "مش شات",
            "مش كتابة",
            "بلاش كتابة",
            "مش نص",
            "بصوت عالي",
            "بصوتك الطبيعي",
            "voice",
            "voice note",
            "بالڤويس",
            "بالفويز"
        ).forEach { assertTrue(it, wants(it)) }
    }

    /** Spelling variants are one word after normalisation. */
    @Test
    fun theSpellingHeTypesDoesNotMatter() {
        assertTrue(wants("بالصوت"))
        assertTrue(wants("بالصَوت"))
        assertTrue(wants("بالصــوت"))
        assertTrue(wants("بصوتك"))
        assertTrue(wants("بصوتِك"))
        // The Farsi yeh (U+06CC) and the keheh (U+06A9) that a Persian/Arabic keyboard produces
        // are the same letters as ي and ك, so «فویس» and «فويس» are one word.
        assertEquals(VoiceLexicon.norm("\u0641\u0648\u064A\u0633"), VoiceLexicon.norm("\u0641\u0648\u06CC\u0633"))
        assertEquals(VoiceLexicon.norm("\u0628\u0635\u0648\u062A\u0643"), VoiceLexicon.norm("\u0628\u0635\u0648\u062A\u06A9"))
        assertTrue(wants("\u0641\u0648\u06CC\u0633"))
        assertTrue(wants("رسالة صوتيه"))
        assertTrue(wants("رسالة صوتية"))
    }

    /** A denial wins, even with a voice word in the sentence. */
    @Test
    fun aDenialSwitchesItOff() {
        listOf(
            "ما تحكيش بصوت",
            "من غير صوت",
            "بلا صوت",
            "بلاش صوت",
            "اكتبي بدل الصوت",
            "بالكتابة أحسن",
            "مش صوت، كتابة",
            "متتكلميش"
        ).forEach { assertFalse(it, wants(it)) }
    }

    /** A question about the voice is a question, not a request to speak. */
    @Test
    fun aQuestionAboutTheVoiceIsNotARequestForIt() {
        listOf(
            "محرك الصوت شغال؟",
            "إيه الأصوات اللي عندك؟",
            "الصوت عندك بيشتغل؟",
            "امتى هتتكلمي؟"
        ).forEach { assertFalse(it, wants(it)) }
    }

    @Test
    fun ordinaryMessagesAreNotVoice() {
        listOf("ازيك النهاردة؟", "احفظي إن اسمي أحمد", "اعمليلي ملف وورد", "قوليلي إيه الأخبار")
            .forEach { assertFalse(it, wants(it)) }
    }
}

    /** His sentence, 30 Dec: the «مش» in front of «بالكتابة» was ignored and voice was refused. */
    @Test
    fun aNegatedWritingIsAVoiceAsk() {
        assertTrue(wants("عرفي نفسك بالصوت مش بالكتابة"))
        assertTrue(wants("عرفي نفسك بالصوت مش كتابة"))
        assertTrue(wants("قوليها مش بالكتابة"))
    }

    /** «بالكتابة» on its own is still a denial: the fix must not turn a denial into a request. */
    @Test
    fun aPlainDenialStillDenies() {
        assertFalse(wants("بالكتابة بس"))
        assertFalse(wants("ردي بالكتابة"))
    }
