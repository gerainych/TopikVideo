package com.topikvideo.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.formatTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Одиночный шаг перемотки стрелками. */
private const val SEEK_STEP_MS = 10_000L
/** Ускоренные шаги при удержании стрелки: 15 с → 45 с → 2 мин → 4 мин. */
private val SEEK_RAMP_MS = longArrayOf(15_000L, 45_000L, 120_000L, 240_000L)
/** Пауза после последнего повтора, по истечении которой выполняется реальный seekTo(). */
private const val SEEK_COMMIT_MS = 250L

/** Верхняя строка HUD: название и (для сериалов) сезон/серия на прозрачном фоне. */
@Composable
fun PlayerTitleBar(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    val shadow = Shadow(color = Color.Black, blurRadius = 8f)
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(shadow = shadow),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
        )
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleMedium.copy(shadow = shadow),
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
            )
        }
    }
}

/** Нижняя панель управления встроенным плеером (D-Pad и сенсор). */
@Composable
fun PlayerControls(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playFocus: FocusRequester,
    showEpisodeNav: Boolean,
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
            .background(Color(0x66000000))
            .padding(horizontal = 40.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SeekRow(
            positionMs = positionMs,
            durationMs = durationMs,
            onSeekTo = onSeekTo,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showEpisodeNav) {
                CircleControlButton(icon = "⏮", onClick = onPrevious)
            }
            CircleControlButton(
                icon = if (isPlaying) "⏸" else "▶",
                onClick = onTogglePlay,
                primary = true,
                modifier = Modifier.focusRequester(playFocus),
            )
            if (showEpisodeNav) {
                CircleControlButton(icon = "⏭", onClick = onNext)
            }
            Box(Modifier.weight(1f))
            PillButton("Аудио", onAudio)
            PillButton("Субтитры", onSubtitles)
            PillButton("Выход", onExit)
        }
    }
}

/** Минималистичная круглая полупрозрачная кнопка с белой подсветкой при фокусе. */
@Composable
private fun CircleControlButton(
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(if (primary) 72.dp else 60.dp)
            .clip(CircleShape)
            .background(if (focused) Color.White else Color(0x33FFFFFF))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.headlineSmall,
            color = if (focused) Color.Black else Color.White,
        )
    }
}

/** Небольшая полупрозрачная кнопка-«таблетка» для вторичных действий. */
@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = CircleShape
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (focused) Color.White else Color(0x33FFFFFF))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (focused) Color.Black else Color.White,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Полноширинная строка перемотки: прогрессивное ускорение при удержании, тап на сенсоре. */
@Composable
private fun SeekRow(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    // Предпросмотр позиции во время перемотки; реальный seekTo выполняется по отпусканию/паузе.
    var previewMs by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    var commitJob by remember { mutableStateOf<Job?>(null) }

    // Предпросмотр сбрасывается только когда реальная позиция догнала перемотанную цель.
    LaunchedEffect(positionMs, previewMs) {
        val target = previewMs ?: return@LaunchedEffect
        if (kotlin.math.abs(positionMs - target) < 1_500L) previewMs = null
    }

    fun commit() {
        commitJob?.cancel()
        commitJob = null
        previewMs?.let(onSeekTo)
    }

    val shownMs = previewMs ?: positionMs
    val fraction = if (durationMs > 0) (shownMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatTime(shownMs),
                style = MaterialTheme.typography.bodyLarge,
                color = if (previewMs != null) TopikColors_Accent else Color.White.copy(alpha = 0.85f),
                fontWeight = if (previewMs != null) FontWeight.Bold else FontWeight.Normal,
            )
            Text(
                text = formatTime(durationMs),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .onPreviewKeyEvent { event ->
                    val left = event.key == Key.DirectionLeft
                    val right = event.key == Key.DirectionRight
                    if (!left && !right) return@onPreviewKeyEvent false
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            val repeats = event.nativeKeyEvent.repeatCount
                            val step = progressiveStep(repeats)
                            val base = previewMs ?: positionMs
                            val target = (base + if (left) -step else step)
                                .coerceIn(0L, durationMs.coerceAtLeast(0L))
                            previewMs = target
                            commitJob?.cancel()
                            commitJob = scope.launch {
                                delay(SEEK_COMMIT_MS)
                                commit()
                            }
                            true
                        }
                        KeyEventType.KeyUp -> {
                            commit()
                            true
                        }
                        else -> false
                    }
                }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0) {
                            previewMs = null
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
                    .background(Color(0x66FFFFFF)),
            )
            Box(
                Modifier.width(width * fraction).height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(TopikColors_Accent),
            )
            Box(
                Modifier
                    .offset(x = (width * fraction) - 10.dp)
                    .size(if (focused) 22.dp else 18.dp)
                    .clip(CircleShape)
                    .background(if (focused) Color.White else TopikColors_Accent),
            )
        }
    }
}

/** Шаг перемотки по счётчику автоповтора клавиши: одиночный — 10 с, далее ускорение. */
private fun progressiveStep(repeats: Int): Long =
    if (repeats <= 0) SEEK_STEP_MS else SEEK_RAMP_MS[(repeats - 1).coerceAtMost(SEEK_RAMP_MS.lastIndex)]

private val TopikColors_Accent = Color(0xFFFF7A18)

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
        color = Color(0xFF17191F),
        modifier = Modifier.padding(32.dp),
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
            if (rows.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.7f),
                )
                TrackRowItem("Закрыть", false, onDismiss, Modifier.focusRequester(firstFocus))
            } else {
                rows.forEachIndexed { index, row ->
                    val label = if (row.selected) "✓ ${row.label}" else row.label
                    TrackRowItem(
                        label = label,
                        selected = row.selected,
                        onClick = { onPick(index) },
                        modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                when {
                    focused -> Color.White
                    selected -> Color(0x33FFFFFF)
                    else -> Color.Transparent
                },
            )
            .border(1.dp, if (focused) Color.White else Color(0x33FFFFFF), shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (focused) Color.Black else Color.White,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
