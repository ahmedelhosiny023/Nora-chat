package com.manzouma.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.manzouma.app.data.AppConfig
import com.manzouma.app.data.AuthState
import com.manzouma.app.ui.ChatHost
import com.manzouma.app.ui.screens.ChatPanel
import com.manzouma.app.ui.screens.TokenScreen
import com.manzouma.app.ui.theme.ManzumaTheme

/**
 * The standalone app: one screen, the chat. Nothing else is reachable from here.
 *
 * The first run on a phone with no token opens on the step that asks for it, once. After it
 * is saved the app opens straight onto the chat, and the only way back to that step is the
 * worker refusing the token.
 */
class ChatOnlyActivity : ComponentActivity() {

    /**
     * The reminders ring as notifications, and on Android 13 and later that needs his yes
     * once. Asking on the first open means the reminder he sets in the first minute is not
     * the one that arrives silently.
     */
    private fun askForNotifications() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return
        val granted = checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) return
        requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    /** The call permission, asked once, so a call she places does not stop at a dialog. */
    private fun askForCalls() {
        val wanted = arrayOf(
            android.Manifest.permission.CALL_PHONE,
            android.Manifest.permission.ANSWER_PHONE_CALLS
        ).filter {
            checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (wanted.isEmpty()) return
        requestPermissions(wanted.toTypedArray(), 4)
    }

    /** The render tool draws inside this window, so the page tells it when it is on show. */
    override fun onResume() {
        super.onResume()
        com.manzouma.app.data.RenderTools.attachActivity(this)
    }

    override fun onPause() {
        com.manzouma.app.data.RenderTools.attachActivity(null)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash is the app's own icon on its navy, and it hands over to the theme the
        // chat already used: nothing white, nothing to flash.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppConfig.load(applicationContext)
        com.manzouma.app.data.BrowserTools.attach(applicationContext)
        com.manzouma.app.data.CallTools.attach(applicationContext)
        com.manzouma.app.data.PlaceTools.attach(applicationContext)
        com.manzouma.app.data.PaymentTools.attach(applicationContext)
        com.manzouma.app.data.BackgroundTools.attach(applicationContext)
        com.manzouma.app.data.SignTools.attach(applicationContext)
        com.manzouma.app.data.VerifyLayer.attach(applicationContext)
        com.manzouma.app.data.JobsTools.attach(applicationContext)
        com.manzouma.app.data.HealthTools.attach(applicationContext)
        com.manzouma.app.data.SendFailure.attach(applicationContext)
        com.manzouma.app.data.SoundTools.attach(applicationContext)
        com.manzouma.app.data.StyleTools.attach(applicationContext)
        com.manzouma.app.data.VaultTools.attach(applicationContext)
        com.manzouma.app.data.DecisionQueue.attach(applicationContext)
        com.manzouma.app.data.DecisionTools.attach(applicationContext)
        com.manzouma.app.data.Registry.attach(applicationContext)
        com.manzouma.app.data.RegistryTools.attach(applicationContext)
        com.manzouma.app.data.PlanDoc.attach(applicationContext)
        com.manzouma.app.data.RenderTools.attach(applicationContext)
        com.manzouma.app.data.Pipeline.attach(applicationContext)
        com.manzouma.app.data.ReplyEngine.attach(applicationContext)
        com.manzouma.app.data.DepsTools.attach(applicationContext)
        com.manzouma.app.data.ParallelJobs.attach(applicationContext)
        com.manzouma.app.data.CommandTools.attach(applicationContext)
        askForNotifications()
        askForCalls()
        setContent {
            ManzumaTheme {
                val scope = rememberCoroutineScope()
                val host = remember { ChatHost(scope, applicationContext) }
                val slice = host.slice()
                // A connector the phone answers itself needs a permission and nothing else:
                // she asks in words, and the system dialog is the one thing that can grant it.
                androidx.compose.runtime.LaunchedEffect(slice.permissionAsk) {
                    when (slice.permissionAsk) {
                        "contacts" -> requestPermissions(
                            arrayOf(android.Manifest.permission.READ_CONTACTS), 2
                        )
                        "calendar" -> requestPermissions(
                            arrayOf(android.Manifest.permission.READ_CALENDAR), 3
                        )
                        "notifications" -> requestPermissions(
                            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 5
                        )
                        "location" -> requestPermissions(
                            arrayOf(
                                android.Manifest.permission.ACCESS_FINE_LOCATION,
                                android.Manifest.permission.ACCESS_COARSE_LOCATION
                            ), 6
                        )
                        "answer_calls" -> requestPermissions(
                            arrayOf(
                                android.Manifest.permission.CALL_PHONE,
                                android.Manifest.permission.ANSWER_PHONE_CALLS
                            ), 7
                        )
                    }
                    if (slice.permissionAsk != null) host.permissionAsked()
                }
                var savedHere by remember { mutableStateOf(false) }
                val needsToken = AuthState.rejected || (!savedHere && !AppConfig.isConfigured)
                if (needsToken) {
                    TokenScreen(
                        language = slice.language,
                        background = slice.chatBackground ?: slice.customBackground,
                        onSave = { value ->
                            val saved = AppConfig.saveToken(applicationContext, value)
                            if (saved) {
                                AuthState.accepted()
                                savedHere = true
                            }
                            saved
                        }
                    )
                } else {
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier.fillMaxSize()
                    ) {
                        ChatPanel(
                            uiState = slice,
                            actions = host.actions(onClose = { finish() })
                        )
                        com.manzouma.app.ui.screens.BrowserLayer(
                            visible = com.manzouma.app.data.BrowserTools.visible.value,
                            onClose = { com.manzouma.app.data.BrowserTools.hide() }
                        )
                    }
                }
            }
        }
    }
}
