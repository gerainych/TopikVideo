package com.topikvideo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** D-Pad диалог «Написать разработчику»: поле сообщения и кнопки отправки/отмены. */
@Composable
fun FeedbackDialog(
    sending: Boolean,
    result: String?,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = { if (!sending) onDismiss() }) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(
                modifier = Modifier.widthIn(min = 420.dp, max = 620.dp).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Написать разработчику",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                if (result != null) {
                    Text(
                        text = result,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TopikColors.Success,
                    )
                    TvButton(
                        text = "Закрыть",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        primary = true,
                    )
                } else {
                    Text(
                        text = "Опишите проблему или предложение — сообщение уйдёт разработчику вместе с версией приложения и моделью устройства.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TopikColors.TextSecondary,
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(4000) },
                        enabled = !sending,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp).focusRequester(focus),
                        placeholder = { Text("Текст сообщения", color = TopikColors.TextSecondary.copy(alpha = 0.6f)) },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TopikColors.TextPrimary,
                            unfocusedTextColor = TopikColors.TextPrimary,
                            disabledTextColor = TopikColors.TextSecondary,
                            focusedContainerColor = TopikColors.FieldBackground,
                            unfocusedContainerColor = TopikColors.FieldBackground,
                            focusedBorderColor = TopikColors.Accent,
                            unfocusedBorderColor = TopikColors.Outline,
                            cursorColor = TopikColors.Accent,
                        ),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvButton(
                            text = if (sending) "Отправка…" else "Отправить",
                            enabled = !sending && text.isNotBlank(),
                            onClick = { if (text.isNotBlank()) onSend(text.trim()) },
                            modifier = Modifier.weight(1f),
                            primary = true,
                        )
                        TvButton(
                            text = "Отмена",
                            enabled = !sending,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
