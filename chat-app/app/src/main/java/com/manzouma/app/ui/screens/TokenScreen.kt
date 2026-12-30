package com.manzouma.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manzouma.app.data.AppLanguage
import com.manzouma.app.data.BiText
import com.manzouma.app.ui.components.AppBackdropBlur
import com.manzouma.app.ui.components.ManzumaScreenBackdrop

/**
 * The one step before the chat on a phone that has no token yet.
 *
 * It is the app's own surface, the same backdrop every page reads, one field and one button
 * in the shape the app already uses. The token is saved on the phone and asked for once:
 * after this the app opens straight onto the chat.
 */
@Composable
internal fun TokenScreen(
    language: AppLanguage,
    background: ImageBitmap? = null,
    onSave: (String) -> Boolean
) {
    var typed by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }

    fun submit() {
        if (typed.isBlank()) return
        refused = !onSave(typed)
    }

    ManzumaScreenBackdrop(
        strictSolidBelow40 = true,
        customBackground = background,
        blurCustomBackground = true,
        customBackgroundBlurRadius = AppBackdropBlur
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = BiText("رمز التطبيق", "App token").get(language),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                InLanguageDirection(language) {
                    Text(
                        text = BiText(
                            "الرمز بيجي من صاحب السيرفر. بيتحفظ على الجهاز، وبعدها التطبيق بيفتح على الشات على طول.",
                            "The token comes from whoever runs the server. It is saved on this phone, and the app opens straight onto the chat after that."
                        ).get(language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, start = 8.dp, end = 8.dp)
                    )
                }
                MaskedTokenField(
                    value = typed,
                    language = language,
                    onValueChange = {
                        typed = it.trim()
                        refused = false
                    },
                    onSubmit = { submit() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp)
                )
                if (refused) {
                    Text(
                        text = BiText("ما زبط الحفظ.", "Could not save it.").get(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF6B6B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        textAlign = TextAlign.Center
                    )
                }
                TaskActionButton(
                    label = BiText("تم", "Done").get(language),
                    // The same body as the settings sheet's "تم", dimmed while there is
                    // nothing to save so it does not read as ready before he types.
                    accent = if (typed.isNotBlank()) Color(0xFF35D6F2) else Color.White.copy(alpha = 0.55f),
                    cornerRadius = 24.dp,
                    enabled = typed.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(top = 18.dp),
                    onClick = { submit() }
                )
            }
        }
    }
}

/**
 * The app is right-to-left. An English sentence inside it is not, so it is measured in its
 * own direction and its full stop stays at the end of the sentence rather than jumping to
 * the left edge. The Arabic path is untouched: same direction it already had.
 */
@Composable
private fun InLanguageDirection(language: AppLanguage, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalLayoutDirection provides if (language == AppLanguage.EN) {
            LayoutDirection.Ltr
        } else {
            LayoutDirection.Rtl
        }
    ) {
        content()
    }
}

/**
 * The field the token is typed into: the app's own rounded rectangle, its own accent, and
 * the characters hidden the way a password is. The masking API here is deprecated in favour
 * of BasicSecureTextField, which is still experimental in this Compose version; hiding the
 * token is worth more than the deprecation, and this is the only place the app types a secret.
 */
@Suppress("DEPRECATION")
@Composable
private fun MaskedTokenField(
    value: String,
    language: AppLanguage,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = Color.White,
            textAlign = TextAlign.Center
        ),
        shape = RoundedCornerShape(14.dp),
        placeholder = {
            Text(
                text = BiText("الصق الرمز هنا", "Paste the token here").get(language),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.38f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF35D6F2),
            unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
            cursorColor = Color(0xFF35D6F2),
            focusedContainerColor = Color.Black.copy(alpha = 0.22f),
            unfocusedContainerColor = Color.Black.copy(alpha = 0.22f)
        ),
        modifier = modifier
    )
}
