package com.topikvideo.app.ui.settings

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

private const val FEEDBACK_TITLE = "Написать разработчику"
private const val FEEDBACK_HINT =
    "Опишите проблему или предложение — сообщение уйдёт разработчику вместе с версией приложения и моделью устройства."

/** Диалог «Написать разработчику»: на ТВ — D-Pad, на телефоне/планшете — широкий адаптивный. */
@Composable
fun FeedbackDialog(
    sending: Boolean,
    result: String?,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val uiModeManager = remember(context) {
        context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    }
    val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

    if (isTv) {
        TvFeedbackDialog(sending, result, onSend, onDismiss)
    } else {
        TouchFeedbackDialog(sending, result, onSend, onDismiss)
    }
}

/** Привычный D-Pad диалог для Android TV. */
@Composable
private fun TvFeedbackDialog(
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
                FeedbackTitle()
                if (result != null) {
                    Text(result, style = MaterialTheme.typography.bodyLarge, color = TopikColors.Success)
                    TvButton(
                        text = "Закрыть",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        primary = true,
                    )
                } else {
                    FeedbackHint()
                    FeedbackTextField(
                        value = text,
                        onValueChange = { text = it.take(4000) },
                        enabled = !sending,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp).focusRequester(focus),
                    )
                    FeedbackButtons(sending = sending, text = text, onSend = onSend, onDismiss = onDismiss)
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** Адаптивное диалоговое окно для телефонов и планшетов: ширина, прокрутка и отступ от клавиатуры. */
@Composable
private fun TouchFeedbackDialog(
    sending: Boolean,
    result: String?,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val scroll = rememberScrollState()

    Dialog(
        onDismissRequest = { if (!sending) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TopikColors.Card,
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 600.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().imePadding().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FeedbackTitle()
                if (result != null) {
                    Column(
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(scroll),
                    ) {
                        Text(result, style = MaterialTheme.typography.bodyLarge, color = TopikColors.Success)
                    }
                    TvButton(
                        text = "Закрыть",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        primary = true,
                    )
                } else {
                    Column(
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(scroll),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FeedbackHint()
                        FeedbackTextField(
                            value = text,
                            onValueChange = { text = it.take(4000) },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp).focusRequester(focus),
                        )
                    }
                    // Нижний ряд кнопок всегда виден — и над клавиатурой, и при её сворачивании.
                    FeedbackButtons(sending = sending, text = text, onSend = onSend, onDismiss = onDismiss)
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun FeedbackTitle() {
    Text(
        text = FEEDBACK_TITLE,
        style = MaterialTheme.typography.headlineSmall,
        color = TopikColors.TextPrimary,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun FeedbackHint() {
    Text(
        text = FEEDBACK_HINT,
        style = MaterialTheme.typography.bodyMedium,
        color = TopikColors.TextSecondary,
    )
}

@Composable
private fun FeedbackTextField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = modifier,
        minLines = 4,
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
}

@Composable
private fun FeedbackButtons(
    sending: Boolean,
    text: String,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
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
