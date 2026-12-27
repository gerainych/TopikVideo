package com.topikvideo.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.formatTime
import com.topikvideo.app.ui.theme.TopikColors

private const val SEEK_STEP_MS = 10_000L

/** Нижняя панель управления встроенным плеером (D-Pad и сенсор). */
@Composable
fun PlayerControls(
    title: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playFocus: FocusRequester,
    onExit: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                color = TopikColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            TvButton("Выход", onExit)
        }
        // Полноширинная строка перемотки: стрелки Влево/Вправо на пульте, тап на сенсоре.
        SeekRow(
            positionMs = positionMs,
            durationMs = durationMs,
            onSeekTo = onSeekTo,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvButton("⏮ Предыдущее", onPrevious, Modifier.weight(1f))
            TvButton(
                text = if (isPlaying) "⏸ Пауза" else "▶ Плей",
                onClick = onTogglePlay,
                modifier = Modifier.weight(1.4f).focusRequester(playFocus),
                primary = true,
            )
            TvButton("Следующее ⏭", onNext, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton("Аудио", onAudio)
            TvButton("Субтитры", onSubtitles)
        }
    }
}

/** Полноширинная строка перемотки с временем, фокусом D-Pad и поддержкой тапа. */
@Composable
private fun SeekRow(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val fraction = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatTime(positionMs),
                style = MaterialTheme.typography.bodyLarge,
                color = TopikColors.TextSecondary,
            )
            Text(
                text = formatTime(durationMs),
                style = MaterialTheme.typography.bodyLarge,
                color = TopikColors.TextSecondary,
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft -> {
                            onSeekTo(positionMs - SEEK_STEP_MS)
                            true
                        }
                        Key.DirectionRight -> {
                            onSeekTo(positionMs + SEEK_STEP_MS)
                            true
                        }
                        else -> false
                    }
                }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0) {
                            val target = (durationMs * (offset.x / size.width)).toLong()
                            onSeekTo(target)
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val width = maxWidth
            Box(
                Modifier.fillMaxWidth().height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(TopikColors.Outline),
            )
            Box(
                Modifier.width(width * fraction).height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(TopikColors.Accent),
            )
            Box(
                Modifier
                    .offset(x = (width * fraction) - 9.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (focused) TopikColors.FocusBorder else TopikColors.Accent),
            )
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
