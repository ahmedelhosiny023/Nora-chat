package com.manzouma.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.data.NoraDialect
import com.manzouma.app.data.Persona
import com.manzouma.app.ui.components.LiquidGlassSurface
import com.manzouma.app.ui.components.springPressable

/**
 * «الصوت»: the voice she speaks with, and the one list he picks it from.
 *
 * The row reads the app's own settings file - the stored choice, or lv_female by default - and
 * tapping it opens the nine voices. Each one says what it needs: the two that live on the phone
 * work with no network, the seven Gemini voices need it. Nothing here calls a voice "voice-over"
 * and nothing splits the list in two (his correction, 30 Dec).
 */
@Composable
private fun VoicePickerRow(language: AppLanguage) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val open = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val current = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            com.manzouma.app.data.VoiceCatalog.DEFAULT to com.manzouma.app.data.VoiceCatalog.LOCAL
        )
    }
    androidx.compose.runtime.LaunchedEffect(context) {
        val stored = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.manzouma.app.data.VoiceSettings.of(context).speaksWith() }.getOrNull()
        }
        if (stored != null) {
            current.value = stored.second.ifBlank { com.manzouma.app.data.VoiceCatalog.DEFAULT } to stored.first
        }
    }
    val choice = com.manzouma.app.data.VoiceCatalog.find(current.value.first)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .clickable { open.value = !open.value }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = BiText("الصوت", "Voice").get(language),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.66f)
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = current.value.first + (choice?.needs?.let { " · " + it.get(language) } ?: ""),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.testTag("settings_voice_current")
        )
    }
    if (open.value) {
        com.manzouma.app.data.VoiceCatalog.all().forEach { voice ->
            val picked = voice.id == current.value.first
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = if (picked) 0.12f else 0.04f))
                    .clickable {
                        current.value = voice.id to voice.engine
                        open.value = false
                        scope.launch {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                com.manzouma.app.data.VoiceSettings.of(context)
                                    .choose(voice.engine, voice.id)
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = voice.id,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = voice.needs.get(language),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        }
    }
}

/**
 * «الإعدادات»: the sheet the three dots open. The persona is the part he chooses: her
 * name, the dialect she answers in, her mood and her voice. Nothing here changes the chat's
 * own look; these are words she uses, not a new surface.
 */
@Composable
fun SettingsSheet(
    persona: Persona,
    language: AppLanguage = AppLanguage.AR,
    onClose: () -> Unit = {},
    onPersona: (Persona) -> Unit = {},
    onSecurity: () -> Unit = {}
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF04121B).copy(alpha = 0.55f))
                .springPressable(onClick = onClose)
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            // The sheet sits over the thread, so it carries its own dark backing: the glass
            // alone let the bubbles behind it read through the words (render, ٢٨ ديسمبر).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF0A121B).copy(alpha = 0.96f))
            ) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp,
                sheen = false,
                rimGlow = true
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = BiText("الإعدادات", "Settings").get(language),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = BiText("شخصية نورا", "Nora's persona").get(language),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingRow(
                        label = BiText("الاسم", "Name").get(language),
                        value = persona.name
                    )
                    Spacer(Modifier.height(10.dp))
                    DialectRow(
                        label = BiText("اللهجة", "Dialect").get(language),
                        current = persona.dialect,
                        onPick = { onPersona(persona.copy(dialect = it)) }
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingRow(
                        label = BiText("المزاج", "Mood").get(language),
                        value = persona.mood
                    )
                    Spacer(Modifier.height(10.dp))
                    // One list, one setting, and the voice he picks is the voice she speaks
                    // with. It used to be a fixed word that read nothing; it is now read from
                    // the app's own file and he can change it here.
                    VoicePickerRow(language = language)

                    Spacer(Modifier.height(16.dp))
                    // The one door to the permissions, the vault and his machine. A row, not
                    // a second menu: the menus stay exactly as he approved them.
                    TaskActionButton(
                        label = BiText("الأمان والأذونات", "Security and permissions").get(language),
                        accent = Color(0xFF7FE3A1),
                        cornerRadius = 14.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSecurity
                    )
                    Spacer(Modifier.height(10.dp))
                    // «تم» is the sheet's own button, the same one the app uses everywhere,
                    // full width at the sheet's foot instead of a squeezed label up top.
                    TaskActionButton(
                        label = BiText("تم", "Done").get(language),
                        accent = Color(0xFF35D6F2),
                        cornerRadius = 24.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onClose
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
            }
        }
    }
}

@Composable
private fun SettingRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.66f)
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White
        )
    }
}

@Composable
private fun DialectRow(label: String, current: NoraDialect, onPick: (NoraDialect) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.66f)
        )
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The same button as everywhere else; the chosen one is the one lit in the
            // accent colour. Nothing about the shape changes between the two.
            NoraDialect.entries.forEach { dialect ->
                val picked = dialect == current
                TaskActionButton(
                    label = dialect.label.get(AppLanguage.AR),
                    accent = if (picked) Color(0xFF35D6F2) else Color.White.copy(alpha = 0.55f),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = { onPick(dialect) }
                )
            }
        }
    }
}
