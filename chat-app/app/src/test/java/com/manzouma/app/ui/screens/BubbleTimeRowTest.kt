package com.manzouma.app.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.ui.theme.ManzumaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A send that failed can be removed from the thread in one tap.
 *
 * His screen on 30 Dec: a message he sent at 1:24 with a red line under it at 10:24, and the
 * only way out was the long-press menu, which does not say so. The red line now carries the
 * retry and, beside it, «امسح».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class BubbleTimeRowTest {

    @get:Rule
    val rule = createComposeRule()

    private val message = ChatMessage(
        id = "m1",
        text = BiText("صوت", "voice"),
        isFromNora = false,
        timeLabel = BiText("١:٢٤ ص", "1:24 AM"),
        sentAt = 1_798_600_000_000L
    )

    @Test
    fun aFailedSendOffersTheRetryAndAWayToClearIt() {
        var retried = false
        var cleared = false
        rule.setContent {
            ManzumaTheme {
                BubbleTimeRow(
                    message = message,
                    lang = AppLanguage.AR,
                    now = { 1_798_600_100_000L },
                    topicReplies = 0,
                    hasOpenTopic = false,
                    failedCloud = true,
                    failedReason = "السيرفر لسه بيعالج الرسالة، جرّب تاني بعد لحظة",
                    onRetryCloud = { retried = true },
                    onClear = { cleared = true }
                )
            }
        }
        rule.onNodeWithTag("chat_retry_m1").assertExists()
        rule.onNodeWithTag("chat_clear_m1").assertExists()
        rule.onNodeWithTag("chat_clear_m1").performClick()
        rule.waitForIdle()
        assertTrue("the clear control removes the message", cleared)
        assertTrue("and it does not stand in for the retry", !retried)
    }

    /** A send that went through has neither control: nothing to retry, nothing to clear. */
    @Test
    fun aSentMessageCarriesNeitherControl() {
        rule.setContent {
            ManzumaTheme {
                BubbleTimeRow(
                    message = message,
                    lang = AppLanguage.AR,
                    now = { 1_798_600_100_000L },
                    topicReplies = 0,
                    hasOpenTopic = false,
                    failedCloud = false
                )
            }
        }
        rule.onNodeWithTag("chat_retry_m1").assertDoesNotExist()
        rule.onNodeWithTag("chat_clear_m1").assertDoesNotExist()
    }
}
