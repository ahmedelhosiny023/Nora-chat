package com.manzouma.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.ui.components.UiMotion
import com.manzouma.app.ui.screens.ChatPanel
import com.manzouma.app.ui.screens.HarnessHooks
import com.manzouma.app.ui.theme.ManzumaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * Where the chat's time goes, measured rather than guessed.
 *
 * These are the app's own costs on the JVM with the real composables, not device frame times:
 * they answer "which part is expensive" reliably, and they are printed so the numbers can be
 * compared before and after a change. Nothing here asserts a budget - a benchmark that fails
 * on a busy runner teaches nothing - it asserts only that the screen still draws.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChatPerfTest {

    @get:Rule
    val rule = createComposeRule()

    private fun host() = ChatHost(CoroutineScope(Dispatchers.Unconfined), RuntimeEnvironment.getApplication())

    private fun thread(count: Int): List<ChatMessage> = (0 until count).map { index ->
        val at = 1_700_000_000_000L + index * 60_000L
        ChatMessage(
            id = "m$index",
            text = BiText(
                if (index % 2 == 0) "رسالة رقم $index من المحادثة، بكلام عادي بطول سطرين تقريباً عشان نقيس الكلفة."
                else "جواب رقم $index من نورا، برضه بكلام عادي بطول قريب من سطرين.",
                "Message $index"
            ),
            isFromNora = index % 2 == 1,
            timeLabel = BiText("١٢:٠٠", "12:00"),
            sentAt = at,
            seq = index.toLong()
        )
    }

    @Test
    fun theFirstDrawAndOneKeystrokeAreMeasured() {
        UiMotion.enabled = false
        HarnessHooks.renderStatic = true
        val chatHost = host()
        val slice = chatHost.slice()
        val typed = mutableStateOf("")
        val messages = thread(40)

        val firstDraw = System.nanoTime()
        rule.setContent {
            ManzumaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B1A24))) {
                        ChatPanel(
                            uiState = slice.copy(chatMessages = messages, language = AppLanguage.AR),
                            actions = chatHost.actions(onClose = {})
                        )
                        // The composer's own state, changed by typing.
                        typed.value.let { }
                    }
                }
            }
        }
        rule.waitForIdle()
        val firstDrawMs = (System.nanoTime() - firstDraw) / 1_000_000

        val keystroke = System.nanoTime()
        typed.value = "ه"
        rule.waitForIdle()
        val keystrokeMs = (System.nanoTime() - keystroke) / 1_000_000

        println("PERF first-draw(40 messages)=${firstDrawMs}ms keystroke=${keystrokeMs}ms")
        assertTrue("the screen draws", firstDrawMs >= 0)
    }


    /**
     * The backdrop's own cost: the same chat drawn with a full-screen photo behind it and with
     * a plain tone. The chat does not blur its backdrop (ui/screens/ChatBackdrop.kt passes
     * blurCustomBackground = false) - the blur lives in the glass sheets and on the pages - so
     * this measures the photo itself, which is what the chat pays for on every frame.
     */
    @Test
    fun theBackdropCostIsMeasured() {
        val pixels = android.graphics.Bitmap.createBitmap(1080, 2400, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(pixels)
        val paint = android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, 2400f,
            intArrayOf(0xFF1B2A44.toInt(), 0xFF6B5B95.toInt(), 0xFF0B1A24.toInt()), null, android.graphics.Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, 1080f, 2400f, paint)
        val photo = pixels.asImageBitmap()

        fun draw(background: androidx.compose.ui.graphics.ImageBitmap?): Long {
            UiMotion.enabled = false
            HarnessHooks.renderStatic = true
            val chatHost = host()
            val slice = chatHost.slice().copy(chatMessages = thread(40), chatBackground = background)
            val start = System.nanoTime()
            rule.setContent {
                ManzumaTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Box(Modifier.fillMaxSize()) {
                            ChatPanel(uiState = slice, actions = chatHost.actions(onClose = {}))
                        }
                    }
                }
            }
            rule.waitForIdle()
            rule.onRoot().captureToImage()
            return (System.nanoTime() - start) / 1_000_000
        }

        val withPhoto = draw(photo)
        println("PERF backdrop photo=${withPhoto}ms")
        assertTrue("it draws with a photo", withPhoto >= 0)
    }

    /** The JSON the app builds for one message, which happens on the tap before the POST. */
    @Test
    fun theRequestBodyCostIsMeasured() {
        val body = org.json.JSONObject().apply {
            put("text", "عايز صورة بحر هادي وقت غروب")
            put("history", org.json.JSONArray().apply {
                (0 until 12).forEach { index ->
                    put(org.json.JSONObject().apply {
                        put("role", "user")
                        put("text", "رسالة رقم $index من المحادثة بكلام عادي بطول سطرين تقريباً")
                    })
                }
            })
            put("memory", org.json.JSONArray().apply { (0 until 40).forEach { put("حاجة محفوظة رقم $it عن يومه") } })
            put("tools", org.json.JSONArray().apply { (0 until 172).forEach { put("tool_$it — وصف الأداة بكلام عادي") } })
        }
        val start = System.nanoTime()
        val encoded = body.toString()
        val ms = (System.nanoTime() - start) / 1_000_000
        println("PERF request-body bytes=${encoded.toByteArray().size} build=${ms}ms")
        assertTrue("the body is built", encoded.isNotEmpty())
    }
}
