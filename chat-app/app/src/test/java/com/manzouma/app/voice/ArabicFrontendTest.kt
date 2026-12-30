package com.manzouma.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Kotlin front end against the model's own: the same vowelled phrases, the same tokens.
 *
 * The expected lines come from running the original Python front end (arabic_frontend.py, the
 * one the ONNX model was exported for) on these phrases, so a difference here means the voice
 * would say something different from what the model was trained to say.
 */
class ArabicFrontendTest {

    private val oracle: List<Triple<String, String, String>> = listOf(
        Triple(
            "السَّلامُ عَلَيْكُم وَرَحْمَةُ اللهِ وَبَرَكاتُهُ", "",
            "ʔassalˈaːm ʕalˈeːkum warˈɑħme llˤˈɑːh wabarɑkˈaːto"
        ),
        Triple("أَهْلاً وَسَهْلاً", "", "ʔˈahlaː wasˈahlaː"),
        Triple("كِيفَك", "", "kˈeːfak"),
        Triple("هَلْ هَذا التَّطْبيقُ مُفيد", "", "hˈal hˈaːda tˤtˤɑtˤbˈiːʔ mˈufjd"),
        Triple("بَدِّي أَرْتِب يَوْمِي", "", "bˈeddi ʔˈartib jˈoːmiː"),
        Triple(
            "عِنْدِي مُكالْمَة مَعَ الْمُوَرِّد السَّاعَة أَحَد عَشَر", "",
            "ʕˈendi mukˈaːlme mˈaʕi lmuwˈarridi ssˈaːʕa ʔˈaħad ʕˈaʃar"
        ),
        Triple("الْحَمْدُ لِلهِ", "", "ʔalħˈamd lillˈaːhi"),
        Triple("شُكْراً كْتِير", "", "ʃˈukrɑː ktˈiːr"),
        Triple("مِنْ الْبَيْت لِلشَّغْل", "", "mˈin lbˈeːt liʃʃˈaɣl"),
        Triple("كِتابُهُ جَدِيد", "", "kitˈaːbo ʒadˈiːd"),
        Triple("مَدْرَسَة كَبِيرَة", "", "mˈadrɑse kabˈiːrɑ"),
        Triple("قَدِيم وَجَدِيد", "", "ʔadˈiːm waʒadˈiːd")
    )

    @Test
    fun thePortSaysWhatTheModelSays() {
        for ((phrase, punct, expected) in oracle) {
            val shown = ArabicFrontend.show(ArabicFrontend.phonemizePhrase(phrase, punct))
            assertEquals(phrase, expected, shown)
        }
    }

    @Test
    fun punctuationBecomesTheModelsOwnMark() {
        val tokens = ArabicFrontend.phonemizePhrase("كِيفَك", "؟")
        assertEquals("?", tokens[tokens.size - 2].p)
        assertTrue(tokens.first().p == "^")
        val comma = ArabicFrontend.phonemizePhrase("أَهْلاً", "،")
        assertEquals(",", comma[comma.size - 2].p)
    }

    @Test
    fun everyTokenIsOneTheModelKnows() {
        val known = setOf(
            "^", "$", " ", ",", ".", "?", "!", ";", ":", "…",
            "b", "d", "dʒ", "dˤ", "f", "h", "j", "k", "l", "lˤ", "m", "n", "q", "r", "s", "sˤ",
            "t", "tˤ", "w", "x", "z", "zˤ", "ʒ", "ð", "ðˤ", "ħ", "ɣ", "ʃ", "ʔ", "ʕ", "θ",
            "a", "i", "u", "aː", "iː", "uː", "ɑ", "ɑː", "eː", "oː", "e", "o"
        )
        for ((phrase, punct, _) in oracle) {
            for (phone in ArabicFrontend.phonemizePhrase(phrase, punct)) {
                assertTrue("${phone.p} is not a symbol the model knows ($phrase)", phone.p in known)
            }
        }
    }
}
