package com.topikvideo.app.ui.magnet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.topikvideo.app.data.magnet.MagnetLink
import com.topikvideo.app.ui.components.TopikTextField
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** Прямая вставка magnet-ссылки. */
@Composable
fun MagnetDialog(onPlay: (String) -> Unit, onDismiss: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val submit = { if (MagnetLink.parse(input) != null) onPlay(input) else invalid = true }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Вставить Magnet-ссылку",
                    style = MaterialTheme.typography.titleLarge,
                    color = TopikColors.TextPrimary,
                )
                TopikTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        invalid = false
                    },
                    placeholder = "magnet:?xt=urn:btih:…",
                    imeAction = ImeAction.Go,
                    onSubmit = submit,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                if (invalid) Text("Некорректная magnet-ссылка", color = TopikColors.Error)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton("Смотреть", submit, primary = true)
                    TvButton("Отмена", onDismiss)
                }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            }
        }
    }
}
