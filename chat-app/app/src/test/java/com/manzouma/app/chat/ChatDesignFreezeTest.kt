package com.manzouma.app.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import com.manzouma.app.ui.ChatHost
import com.manzouma.app.ui.components.UiMotion
import com.manzouma.app.ui.screens.ChatPanel
import com.manzouma.app.ui.screens.HarnessHooks
import com.manzouma.app.ui.theme.ManzumaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The chat's shape is a constant.
 *
 * His rule, 03:37: the chat screen's design and its windows do not change. Improvements go into
 * the tools, never into the look. This test is what makes that true rather than intended: the
 * real screen is rendered at the same canvas every time, and one pixel of difference fails the
 * gate.
 *
 * An intended visual change is therefore never a side effect of other work - it fails here
 * first, and the only way through is a new golden, which is a separate decision with his word
 * behind it. To make one deliberately: delete nothing, run the test, and the render it refuses
 * is written to build/shots/chat-screen-candidate.png; compare the two, and only then replace
 * src/test/resources/golden/chat-screen.png.
 *
 * The splash is covered by [IconFingerprintTest], which hashes splash_icon.png itself.
 */
@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChatDesignFreezeTest {

    @get:Rule
    val rule = createComposeRule()

    private fun golden(): File = File("src/test/resources/golden/chat-screen.png")

    private fun out(): File = File("build/shots").apply { mkdirs() }

    /** The chat exactly as it opens: the real composable, the real host, the real theme. */
    private fun renderTheChat(): Bitmap {
        UiMotion.enabled = false
        HarnessHooks.renderStatic = true
        val host = ChatHost(CoroutineScope(Dispatchers.Unconfined), RuntimeEnvironment.getApplication())
        rule.setContent {
            ManzumaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B1A24))) {
                        ChatPanel(uiState = host.slice(), actions = host.actions(onClose = {}))
                    }
                }
            }
        }
        rule.waitForIdle()
        return rule.onRoot().captureToImage().asAndroidBitmap()
    }

    private fun save(bitmap: Bitmap, name: String) {
        File(out(), "$name.png").outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }

    @Test
    fun theChatScreenIsPixelForPixelWhatHeApproved() {
        val rendered = renderTheChat()
        save(rendered, "chat-screen-candidate")

        val goldenFile = golden()
        if (!goldenFile.isFile) {
            assertTrue(
                "no golden for the chat screen yet. The render this run produced is at " +
                    "build/shots/chat-screen-candidate.png (${rendered.width}x${rendered.height}). " +
                    "It must be reviewed and committed as ${goldenFile.path} before this test " +
                    "can pass - the chat's look is a constant and its reference is not optional.",
                false
            )
            return
        }

        val approved = BitmapFactory.decodeFile(goldenFile.path)
        assertEquals(
            "the chat's canvas changed size: rendered ${rendered.width}x${rendered.height}, " +
                "approved ${approved.width}x${approved.height}",
            "${approved.width}x${approved.height}",
            "${rendered.width}x${rendered.height}"
        )

        if (!approved.sameAs(rendered)) {
            save(approved, "chat-screen-approved")
            val difference = firstDifference(approved, rendered)
            assertTrue(
                "the chat's look changed, and the chat's look is a constant. " +
                    "First difference: $difference. The render is at " +
                    "build/shots/chat-screen-candidate.png and the approved screen at " +
                    "build/shots/chat-screen-approved.png. A visual change needs his word, " +
                    "then a new golden - never a side effect of other work.",
                false
            )
        }
    }

    /** Where the two screens first disagree, in pixels, so the failure names a place. */
    private fun firstDifference(approved: Bitmap, rendered: Bitmap): String {
        val width = minOf(approved.width, rendered.width)
        val height = minOf(approved.height, rendered.height)
        var differing = 0
        var first = ""
        for (y in 0 until height) {
            for (x in 0 until width) {
                val a = approved.getPixel(x, y)
                val b = rendered.getPixel(x, y)
                if (a != b) {
                    differing += 1
                    if (first.isEmpty()) first = "at ($x, $y) approved #${"%08X".format(a)} now #${"%08X".format(b)}"
                }
            }
        }
        return "$first, $differing pixels differ of ${width * height}"
    }
}
