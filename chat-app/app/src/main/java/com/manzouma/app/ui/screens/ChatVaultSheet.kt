package com.manzouma.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.InAppBrowser
import com.manzouma.app.data.VaultClient
import com.manzouma.app.data.VaultTools
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The vault, as a sheet over the chat — never a second screen.
 *
 * What is saved is listed by name and kind and nothing else: a secret is never shown here, and
 * there is no button that reveals one. Beside it is the audit list: what was used, when, for
 * which task, and whether it worked. Filling happens into the page already open in the app's
 * browser, which is where a password belongs.
 */
@Composable
internal fun ChatVaultSheet(
    lang: AppLanguage,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var secrets by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var uses by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val day = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    fun refresh() {
        scope.launch {
            secrets = VaultClient.secrets()
            uses = VaultClient.audit()
        }
    }

    LaunchedEffect(Unit) { refresh() }

    ChatGlassMenu(
        alignment = PopupAnchor.on(right = true, bottom = true),
        bottomPadding = bottomPadding,
        dropDown = false,
        onDismiss = onClose
    ) {
        Text(
            text = BiText("الخزنة", "Vault").get(lang),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
        Text(
            text = BiText(
                "المحفوظ بالاسم والنوع بس — مفيش سر بيظهر هنا.",
                "Saved items by name and kind only — no secret is shown here."
            ).get(lang),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        if (secrets.isEmpty()) {
            Text(
                text = BiText(
                    "الخزنة فاضية. قول «ضيف في الخزنة <الاسم>» وأنا أعملك صفحة آمنة.",
                    "The vault is empty. Say \"add to the vault <name>\" and I make a secure page."
                ).get(lang),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                modifier = Modifier.padding(12.dp)
            )
        }
        secrets.forEach { item ->
            val label = item.optString("label").ifBlank { item.optString("id") }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(label, color = Color.White, fontSize = 13.sp)
                    Text(
                        item.optString("kind").ifBlank { "login" } +
                            (item.optLong("updated").let { if (it > 0) " — " + day.format(Date(it)) else "" }),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 10.sp
                    )
                }
                Row {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                val browser = InAppBrowser.of(context)
                                val where = browser.where()
                                val site = if (where.startsWith("https://") || where.startsWith("http://")) where else ""
                                val answer = VaultTools.run(
                                    "vault_fill",
                                    mapOf("label" to label, "site" to site, "user" to "")
                                )
                                status = answer.get(lang)
                                busy = false
                                refresh()
                            }
                        }
                    ) { Text(BiText("املأ", "Fill").get(lang), fontSize = 12.sp) }
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                val gone = VaultClient.remove(label)
                                status = if (gone) {
                                    BiText("اتشال «" + label + "».", "Removed \"" + label + "\".").get(lang)
                                } else {
                                    BiText("مقدرتش أشيله.", "I could not remove it.").get(lang)
                                }
                                busy = false
                                refresh()
                            }
                        }
                    ) { Text(BiText("شيل", "Remove").get(lang), fontSize = 12.sp) }
                }
            }
        }
        if (status != null) {
            Text(
                text = status.orEmpty(),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Text(
            text = BiText("آخر استخدام", "Recent uses").get(lang),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        if (uses.isEmpty()) {
            Text(
                text = BiText("لسه مفيش استخدام مسجل.", "Nothing used yet.").get(lang),
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        uses.take(6).forEach { use ->
            val at = use.optLong("at")
            Text(
                text = "- " + use.optString("label") +
                    (if (at > 0) " — " + day.format(Date(at)) else "") +
                    " — " + (if (use.optInt("ok") == 1) "تم" else "فشل") +
                    (use.optString("task").takeIf { it.isNotBlank() }?.let { " (" + it + ")" } ?: ""),
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
            )
        }
    }
}
