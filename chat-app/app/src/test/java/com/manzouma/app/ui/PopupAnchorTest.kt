package com.manzouma.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.ui.components.UiMotion
import com.manzouma.app.ui.screens.ChatAttachMenu
import com.manzouma.app.ui.screens.ChatHeaderMenu
import com.manzouma.app.ui.screens.ChatPagesMenu
import com.manzouma.app.ui.screens.HarnessHooks
import com.manzouma.app.ui.theme.ManzumaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every popup opens on the same side as the button that opened it.
 *
 * His four observations (30 Dec): the grid at the top right opened on the left, the three dots
 * at the top left opened on the right, and the "+" at the bottom left opened on the right. One
 * mirrored anchor caused all of them, and these tests measure where the panel actually lands in
 * a right-to-left page, so the mistake cannot come back quietly.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PopupAnchorTest {

    @get:Rule
    val rule = createComposeRule()

    private fun measure(menu: @Composable () -> Unit): Pair<Float, Float> {
        UiMotion.enabled = false
        HarnessHooks.renderStatic = true
        rule.setContent {
            ManzumaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0B1A24))) {
                        Box(Modifier.fillMaxSize()) { menu() }
                    }
                }
            }
        }
        rule.waitForIdle()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val panel = rule.onNodeWithTag("chat_menu_panel").getUnclippedBoundsInRoot()
        val screenWidth = root.right.value - root.left.value
        val panelCenter = (panel.left.value + panel.right.value) / 2f
        return panelCenter to screenWidth
    }

    @Test
    fun thePagesMenuOpensOnTheRightWhereItsButtonIs() {
        val (center, width) = measure {
            ChatPagesMenu(
                lang = AppLanguage.AR,
                topPadding = 64.dp,
                onConnections = {},
                onReminders = {},
                onMemory = {},
                onDismiss = {}
            )
        }
        assertTrue(
            "the grid is top right, so the sheet belongs on the right half: center=$center width=$width",
            center > width / 2f
        )
    }

    @Test
    fun theHeaderMenuOpensOnTheLeftWhereTheThreeDotsAre() {
        val (center, width) = measure {
            ChatHeaderMenu(
                lang = AppLanguage.AR,
                topPadding = 64.dp,
                onPickBackground = {},
                onSearch = {},
                onClearChat = {},
                onTopics = {},
                onToggleDeep = {},
                deepOn = false,
                deepRemaining = null,
                onSettings = {},
                onDismiss = {}
            )
        }
        assertTrue(
            "the dots are top left, so the menu belongs on the left half: center=$center width=$width",
            center < width / 2f
        )
    }

    @Test
    fun theAttachMenuOpensOnTheLeftWhereThePlusIs() {
        val (center, width) = measure {
            ChatAttachMenu(
                lang = AppLanguage.AR,
                bottomPadding = 96.dp,
                onPickPhoto = {},
                onPickVideo = {},
                onPickFile = {},
                onOpenVault = {},
                onDismiss = {}
            )
        }
        assertTrue(
            "the + is bottom left, so the sheet belongs on the left half: center=$center width=$width",
            center < width / 2f
        )
    }
}
