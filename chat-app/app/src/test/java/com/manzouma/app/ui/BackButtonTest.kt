package com.manzouma.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.manzouma.app.ui.components.BackRow
import com.manzouma.app.ui.components.BackPill
import com.manzouma.app.ui.theme.ManzumaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Back is always on the right, with its arrow pointing right.
 *
 * His rule, given on Nora Cinema on 27 Dec and broken in this app: the memory page had the
 * back control at the top left with a left arrow. The placement now lives in one component and
 * this test measures it in a right-to-left page, so it cannot drift per page again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackButtonTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theBackControlSitsOnTheRightEdge() {
        rule.setContent {
            ManzumaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(8.dp)) {
                        BackRow {
                            BackPill(label = "رجوع", onClick = {}, testTag = "test_back")
                        }
                        Text("صفحة", modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        rule.waitForIdle()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val pill = rule.onNodeWithTag("test_back").getUnclippedBoundsInRoot()
        val width = root.right.value - root.left.value
        val center = (pill.left.value + pill.right.value) / 2f
        assertTrue("back belongs on the right half: center=$center width=$width", center > width / 2f)
    }
}
