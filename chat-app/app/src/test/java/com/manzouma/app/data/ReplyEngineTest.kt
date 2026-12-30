package com.manzouma.app.data

import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The replies engine: the answer comes from his limits, and where the limits say nothing the
 * engine hands the message back instead of inventing an answer.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReplyEngineTest {

    @Before
    fun setUp() {
        ReplyEngine.attach(RuntimeEnvironment.getApplication())
        ReplyEngine.setRules(
            product = "الشورت",
            price = "٤٥٠ جنيه",
            collect = "رقم الموبايل، العنوان",
            forbidden = "خصم، مجاني"
        )
    }

    @Test
    fun aPriceQuestionIsAnsweredWithThePriceHeSet() {
        val answer = ReplyEngine.reply("الشورت", "بكام الشورت؟").ar
        assertTrue(answer, answer.contains("٤٥٠ جنيه"))
    }

    @Test
    fun aForbiddenWordStopsTheReply() {
        val answer = ReplyEngine.reply("الشورت", "في خصم لو طلبت اتنين؟").ar
        assertTrue(answer, answer.contains("خصم"))
        assertTrue(answer, !answer.contains("٤٥٠"))
    }

    @Test
    fun aDataQuestionListsOnlyWhatHeAllows() {
        val answer = ReplyEngine.reply("الشورت", "محتاج رقم الموبايل والعنوان؟").ar
        assertTrue(answer, answer.contains("رقم الموبايل"))
        assertTrue(answer, !answer.contains("بطاقة"))
    }

    @Test
    fun aQuestionOutsideTheLimitsGoesBackToHim() {
        val answer = ReplyEngine.reply("الشورت", "ينفع أشوفه في المعرض؟").ar
        assertTrue(answer, answer.contains("مش هرد من عندي"))
    }

    @Test
    fun aProductWithNoLimitsIsNeverAnswered() {
        val answer = ReplyEngine.reply("منتج تاني", "بكام؟").ar
        assertTrue(answer, answer.contains("ما عندي حدود"))
    }

    @Test
    fun aPriceQuestionWithNoPriceSetIsRefused() {
        ReplyEngine.setRules("تيشيرت", price = "", collect = "", forbidden = "")
        val answer = ReplyEngine.reply("تيشيرت", "بكام التيشيرت؟").ar
        assertTrue(answer, answer.contains("مفيهاش سعر"))
    }
}
