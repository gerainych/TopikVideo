package com.topikvideo.app.ui.playback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** Диалог подготовки потока и сообщения об ошибке. */
@Composable
fun PlaybackOverlay(state: PlaybackState, onCancel: () -> Unit, onDismiss: () -> Unit) {
    val (message, action) = when (state) {
        PlaybackState.Preparing -> "Подготовка видео…" to onCancel
        is PlaybackState.Failed -> state.message to onDismiss
        else -> return
    }
    val preparing = state == PlaybackState.Preparing
    val focus = remember { FocusRequester() }

    Dialog(onDismissRequest = action) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (preparing) CircularProgressIndicator(color = TopikColors.Accent)
                Text(message, style = MaterialTheme.typography.titleMedium, color = TopikColors.TextPrimary)
                TvButton(
                    text = if (preparing) "Отмена" else "Закрыть",
                    onClick = action,
                    modifier = Modifier.focusRequester(focus),
                )
                LaunchedEffect(preparing) { runCatching { focus.requestFocus() } }
            }
        }
    }
}
