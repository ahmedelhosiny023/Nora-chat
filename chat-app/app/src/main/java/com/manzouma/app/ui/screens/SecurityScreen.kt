package com.manzouma.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.ui.components.LiquidGlassSurface

/** One permission, as the page draws it: what it is for, and whether the phone has said yes. */
data class PermissionRow(
    val id: String,
    val title: String,
    val line: String,
    val granted: Boolean
)

/**
 * «الأمان والأذونات»: the three permissions the tools actually need, the vault, and the link
 * to his own machine.
 *
 * Every control here does one real thing and says what happened. Nothing is shown as working
 * because it was drawn: a permission row reads its state from the phone, the vault reads
 * whether it is open, and the machine test reports the address it tried and why it failed.
 */
@Composable
internal fun SecurityScreen(
    language: AppLanguage,
    background: ImageBitmap? = null,
    permissions: List<PermissionRow> = emptyList(),
    vaultHasMaster: Boolean = false,
    vaultOpen: Boolean = false,
    nodeAddress: String = "",
    nodeHasKey: Boolean = false,
    nodeSaid: String? = null,
    onClose: () -> Unit = {},
    onAllow: (String) -> Unit = {},
    onPattern: (List<Int>) -> Unit = {},
    onNodeAddress: (String) -> Unit = {},
    onNodeKey: (String) -> Unit = {},
    onNodeTest: () -> Unit = {}
) {
    NoraPage(
        title = BiText("الأمان والأذونات", "Security and permissions").get(language),
        backLabel = BiText("رجوع", "Back").get(language),
        testTag = "security_back",
        onClose = onClose,
        background = background
    ) {
        Spacer(Modifier.height(14.dp))
        SectionTitle(BiText("الأذونات", "Permissions").get(language))
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            permissions.forEach { row ->
                PermissionCard(row = row, language = language, onAllow = { onAllow(row.id) })
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle(BiText("الخزنة", "Vault").get(language))
        Spacer(Modifier.height(8.dp))
        VaultCard(
            language = language,
            hasMaster = vaultHasMaster,
            open = vaultOpen,
            onPattern = onPattern
        )

        Spacer(Modifier.height(18.dp))
        SectionTitle(BiText("جهازي", "My machine").get(language))
        Spacer(Modifier.height(8.dp))
        NodeCard(
            language = language,
            address = nodeAddress,
            hasKey = nodeHasKey,
            said = nodeSaid,
            onAddress = onNodeAddress,
            onKey = onNodeKey,
            onTest = onNodeTest
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
        color = Color.White.copy(alpha = 0.6f)
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        sheen = false,
        rimGlow = true
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp)) {
            content()
        }
    }
}

@Composable
private fun PermissionCard(row: PermissionRow, language: AppLanguage, onAllow: () -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = row.line,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.66f)
                )
            }
            Spacer(Modifier.size(10.dp))
            if (row.granted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF34D399))
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = BiText("مسموح", "Allowed").get(language),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF34D399)
                    )
                }
            } else {
                TaskActionButton(
                    label = BiText("اسمح", "Allow").get(language),
                    accent = Color(0xFF7FE3A1),
                    cornerRadius = 14.dp,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 96.dp),
                    onClick = onAllow
                )
            }
        }
    }
}

@Composable
private fun VaultCard(
    language: AppLanguage,
    hasMaster: Boolean,
    open: Boolean,
    onPattern: (List<Int>) -> Unit
) {
    Card {
        Text(
            text = when {
                !hasMaster -> BiText(
                    "ارسم نمط من أربع نقط على الأقل. هو الوحيد اللي بيفتح الخزنة، وما بينحفظ نصاً.",
                    "Draw a pattern of at least four dots. It is the only thing that opens the vault, and it is never stored as text."
                ).get(language)
                open -> BiText(
                    "الخزنة مفتوحة على هالتلفون. المفتاح بالذاكرة بس، والسيرفر عنده مشفّر.",
                    "The vault is open on this phone. The key is in memory only, and the server holds ciphertext."
                ).get(language)
                else -> BiText(
                    "الخزنة مقفولة. ارسم النمط لتفتحها.",
                    "The vault is locked. Draw the pattern to open it."
                ).get(language)
            },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = Color.White.copy(alpha = 0.7f)
        )
        if (!open) {
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                PatternLock(
                    accent = Color(0xFF35D6F2),
                    onDone = { drawn -> onPattern(drawn) }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (hasMaster) {
                    BiText("ارسم النمط", "Draw the pattern").get(language)
                } else {
                    BiText("ارسم نمط جديد", "Draw a new pattern").get(language)
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun NodeCard(
    language: AppLanguage,
    address: String,
    hasKey: Boolean,
    said: String?,
    onAddress: (String) -> Unit,
    onKey: (String) -> Unit,
    onTest: () -> Unit
) {
    var key by remember { mutableStateOf("") }
    Card {
        Text(
            text = BiText(
                "عنوان جهازك والمفتاح اللي بيعطيه لك. الاختبار بيحاول مرة وحدة ويقول لك شنو صار.",
                "Your machine's address and the key it gives you. The test tries once and says what happened."
            ).get(language),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = Color.White.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = address,
            onValueChange = onAddress,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    text = "http://192.168.1.20:8080",
                    color = Color.White.copy(alpha = 0.45f)
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF35D6F2),
                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = key,
            onValueChange = { key = it; onKey(it) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    text = if (hasKey) {
                        BiText("المفتاح محفوظ — اكتب غيره لتستبدله", "Key saved — type another to replace it").get(language)
                    } else {
                        BiText("مفتاح الجهاز", "Machine key").get(language)
                    },
                    color = Color.White.copy(alpha = 0.45f)
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF35D6F2),
                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        TaskActionButton(
            label = BiText("اختبر الاتصال", "Test connection").get(language),
            accent = Color(0xFFFFC46B),
            cornerRadius = 14.dp,
            modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 180.dp),
            onClick = onTest
        )
        if (!said.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = said,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}
