package com.topikvideo.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.formatTime
import com.topikvideo.app.ui.theme.TopikColors

/** Нижняя панель управления встроенным плеером (D-Pad и сенсор). */
@Composable
fun PlayerControls(
    title: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playFocus: FocusRequester,
    onExit: () -> Unit,
    onSeekBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekForward: () -> Unit,
    onAudio: () -> Unit,
    onSubtitles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xCC0E0F13))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TopikColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Text(
            text = "${formatTime(positionMs)} / ${formatTime(durationMs)}",
            style = MaterialTheme.typography.bodyLarge,
            color = TopikColors.TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton("Выход", onExit)
            TvButton("-10 с", onSeekBack)
            TvButton(
                text = if (isPlaying) "Пауза" else "Смотреть",
                onClick = onTogglePlay,
                modifier = Modifier.focusRequester(playFocus),
            )
            TvButton("+10 с", onSeekForward)
            TvButton("Аудио", onAudio)
            TvButton("Субтитры", onSubtitles)
        }
    }
}

/** Строка списка дорожек. */
data class TrackRow(val label: String, val selected: Boolean)

/** Панель выбора аудиодорожки или субтитров MKV. */
@Composable
fun TrackPanel(
    title: String,
    rows: List<TrackRow>,
    emptyText: String,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(rows) { runCatching { firstFocus.requestFocus() } }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = TopikColors.Card,
        modifier = Modifier.padding(32.dp),
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TopikColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            if (rows.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TopikColors.TextSecondary,
                )
                TvButton("Закрыть", onClick = onDismiss, modifier = Modifier.focusRequester(firstFocus))
            } else {
                rows.forEachIndexed { index, row ->
                    val label = if (row.selected) "✓ ${row.label}" else row.label
                    TvButton(
                        text = label,
                        onClick = { onPick(index) },
                        primary = row.selected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                    )
                }
            }
        }
    }
}
