package com.topikvideo.app.ui.playback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.settings.PlayerOptionCard
import com.topikvideo.app.ui.theme.TopikColors

/**
 * D-Pad диалог выбора плеера при первом запуске видео.
 *
 * Сканирует установленные на устройстве плееры и показывает их вместе со встроенным
 * ExoPlayer. Две кнопки подтверждения: применить только сейчас или запомнить выбор.
 */
@Composable
fun PlayerChooserDialog(
    onConfirm: (PlayerType, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val installed = remember { PlayerCatalog.installed(context) }
    val options = remember(installed) {
        buildList {
            add(PlayerType.EXOPLAYER)
            installed.forEach { add(it.type) }
        }
    }
    var selected by remember { mutableStateOf(options.firstOrNull() ?: PlayerType.EXOPLAYER) }
    val focus = remember { FocusRequester() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(
                modifier = Modifier.widthIn(min = 420.dp, max = 560.dp).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Чем открыть видео?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Найдены установленные плееры. Выберите подходящий.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TopikColors.TextSecondary,
                )
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    options.forEach { type ->
                        PlayerOptionCard(
                            title = PlayerCatalog.displayName(type),
                            description = if (type == PlayerType.EXOPLAYER) {
                                "Встроенный Media3 ExoPlayer"
                            } else {
                                "Внешнее приложение"
                            },
                            selected = selected == type,
                            onClick = { selected = type },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton(
                        text = "Только в этот раз",
                        onClick = { onConfirm(selected, false) },
                        modifier = Modifier.focusRequester(focus),
                    )
                    TvButton(
                        text = "Запомнить выбор",
                        primary = true,
                        onClick = { onConfirm(selected, true) },
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
