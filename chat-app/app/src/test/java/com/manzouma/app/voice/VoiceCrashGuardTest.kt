package com.manzouma.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 30 Dec crash guard, as far as it can be tested without a phone.
 *
 * The crash itself was a native allocation failure, which no test here can reproduce. What is
 * tested is the piece that keeps it from happening: the text is cut into short pieces before the
 * diacritizer's per-letter loop, and no word is ever split.
 */
class VoiceCrashGuardTest {

    @Test
    fun aLongAnswerIsCutIntoShortPieces() {
        val sentence = "ازيك يا احمد، انا نورا مساعدتك الشامية وجاهزة اساعدك في اي حاجة انت عايزها"
        val pieces = VoiceText.chunk(sentence, 40)
        assertTrue("more than one piece: $pieces", pieces.size > 1)
        for (piece in pieces) {
            val letters = piece.count { it.isLetter() }
            assertTrue("piece of $letters letters is not over 40: $piece", letters <= 40)
        }
    }

    @Test
    fun noWordIsSplitAndNothingIsLost() {
        val sentence = "كلمة قصيرة وبعدها كلمة تانية طويلة شوية وبعدين حاجة اخيرة"
        val pieces = VoiceText.chunk(sentence, 20)
        assertEquals(sentence, pieces.joinToString(" "))
        val words = sentence.split(" ")
        val rebuilt = pieces.joinToString(" ").split(" ")
        assertEquals(words, rebuilt)
    }

    @Test
    fun aShortAnswerStaysOnePiece() {
        assertEquals(listOf("تمام يا احمد"), VoiceText.chunk("تمام يا احمد", 40))
    }

    @Test
    fun emptyTextIsHandedBackNotDropped() {
        assertEquals(listOf(""), VoiceText.chunk("", 40))
    }
}
