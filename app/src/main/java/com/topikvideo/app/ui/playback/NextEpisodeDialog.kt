package com.topikvideo.app.ui.playback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.topikvideo.app.data.settings.LocalAppStrings
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors
import kotlinx.coroutines.delay

/** D-Pad диалог автозапуска следующей серии с обратным отсчётом 5 секунд. */
@Composable
fun NextEpisodeDialog(
    season: Int,
    episode: Int,
    onWatchNow: () -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val focus = remember { FocusRequester() }
    var seconds by remember { mutableIntStateOf(COUNTDOWN_SECONDS) }

    LaunchedEffect(season, episode) {
        seconds = COUNTDOWN_SECONDS
        while (seconds > 0) {
            delay(1000L)
            seconds--
        }
        onWatchNow()
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(
                modifier = Modifier.widthIn(min = 380.dp, max = 560.dp).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = strings.nextEpisode,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Сезон $season, Серия $episode",
                    style = MaterialTheme.typography.titleMedium,
                    color = TopikColors.TextPrimary,
                )
                Text(
                    text = "Через $seconds с…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TopikColors.TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton(
                        text = strings.watchNow,
                        primary = true,
                        onClick = onWatchNow,
                        modifier = Modifier.focusRequester(focus),
                    )
                    TvButton(text = strings.cancel, onClick = onCancel)
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

private const val COUNTDOWN_SECONDS = 5
