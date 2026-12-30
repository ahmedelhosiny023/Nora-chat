package com.manzouma.app

import android.graphics.Bitmap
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
import com.manzouma.app.data.AppConfig
import com.manzouma.app.data.MemoryCloud
import com.manzouma.app.data.MemoryStore
import com.manzouma.app.ui.ChatHost
import com.manzouma.app.ui.components.UiMotion
import com.manzouma.app.ui.screens.ChatPanel
import com.manzouma.app.ui.screens.HarnessHooks
import com.manzouma.app.ui.theme.ManzumaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The memory copy, against the real worker: written from the app's own path, read back, and
 * photographed with the time it really landed.
 *
 * It needs the app token, so it runs only when one is handed in:
 *
 *     NORA_LIVE_TOKEN=... ./gradlew :app:testDebugUnitTest --tests "*MemoryLiveTest"
 *
 * With no token it is skipped, not failed — a build machine without the secret still runs
 * every other test. The token is never printed, never written into a file, and never put in
 * the app: it is read from the environment, used, and dropped.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MemoryLiveTest {

    @get:Rule
    val rule = createComposeRule()

    private fun liveToken(): String = System.getenv("NORA_LIVE_TOKEN").orEmpty().trim()

    @Test
    fun theCopyGoesUpComesBackAndThePageSaysWhen() {
        val token = liveToken()
        assumeTrue("no NORA_LIVE_TOKEN: skipping the live run", token.isNotBlank())

        val app = RuntimeEnvironment.getApplication()
        AppConfig.forTest(AppConfig.BASE_URL, token)

        // One fact, marked as a test, so nothing of his is invented on the way up.
        val store = MemoryStore(app)
        store.all().forEach { store.remove(it.id) }
        val fact = store.add("اختبار الاتصال بالسيرفر — " + System.currentTimeMillis(), "من كلامك")
        assertNotNull("the fact is on the phone", fact)

        // The app's own path: the host restores, then pushes the whole memory.
        val host = ChatHost(CoroutineScope(Dispatchers.Unconfined), app)
        val deadline = System.currentTimeMillis() + 60_000
        while (MemoryCloud.savedAt(app) == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(250)
        }
        val landed = MemoryCloud.savedAt(app)
        assertNotNull("the copy landed on the server", landed)

        // And it is really there: the same fact comes back from a fresh read.
        val back = runBlocking { MemoryCloud.load() }
        assertTrue("the server answered", back.isSuccess)
        val json = back.getOrNull()
        assertNotNull("there is a copy to read", json)
        assertTrue("the fact is in it", json!!.contains("اختبار الاتصال بالسيرفر"))

        // The page as it stands right now, with the real time it landed.
        shoot(host, "30_memory_live")

        // Leave the server as the phone is: nothing kept yet. An empty array is the truth,
        // and it is written through the same route, so this also proves the empty case.
        store.remove(fact!!.id)
        runBlocking { MemoryCloud.save(app, store.toJson()) }
        val afterWipe = runBlocking { MemoryCloud.load() }
        assertTrue(afterWipe.isSuccess)
        assertNull("an empty copy reads as nothing kept", afterWipe.getOrNull())
    }

    private fun shoot(host: ChatHost, name: String) {
        UiMotion.enabled = false
        HarnessHooks.renderStatic = true
        HarnessHooks.renderMemoryOpen = true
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
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val out = File("build/shots").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { stream ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
        }
    }
}
