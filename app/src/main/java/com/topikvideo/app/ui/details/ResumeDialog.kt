package com.topikvideo.app.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.formatTime
import com.topikvideo.app.ui.theme.TopikColors

/**
 * Выбор при возобновлении недосмотренного видео: продолжить с сохранённой позиции
 * или начать сначала.
 */
@Composable
fun ResumeDialog(
    positionMs: Long,
    onContinue: () -> Unit,
    onStartOver: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Продолжить просмотр?",
                    style = MaterialTheme.typography.titleLarge,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "В прошлый раз вы остановились на ${formatTime(positionMs)}.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TopikColors.TextSecondary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton(
                        text = "Продолжить с ${formatTime(positionMs)}",
                        onClick = onContinue,
                        primary = true,
                        modifier = Modifier.focusRequester(focus),
                    )
                    TvButton(text = "Смотреть сначала", onClick = onStartOver)
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
