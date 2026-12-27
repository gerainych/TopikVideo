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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.formatTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Одиночный шаг перемотки стрелками. */
private const val SEEK_STEP_MS = 10_000L
/** Задержка перед началом плавного удержания (после неё включается разгон). */
private const val HOLD_DELAY_MS = 350L
/** Период обновления ползунка при удержании. */
private const val HOLD_TICK_MS = 50L
/** Базовая скорость: ~12 секунд удержания на 45 минут видео (11 250 мс за тик 50 мс). */
private const val HOLD_BASE_STEP_MS = 11_250L
/** Время мягкого разгона от нуля до базовой скорости. */
private const val HOLD_RAMP_MS = 700L

private val AccentOrange = Color(0xFFFF7A18)

/** Верхняя строка HUD: название и (для сериалов) сезон/серия на прозрачном фоне. */
@Composable
fun PlayerTitleBar(title: String, subtitle: String?, modifier: Modifier = Modifier) {    val shadow = Shadow(color = Color.Black, blurRadius = 8f)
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

/**
 * Блок времени в правом верхнем углу HUD: текущее время устройства «HH:mm» обновляется
 * в реальном времени, ниже — расчётное время окончания ролика.
 */
@Composable
fun PlayerClock(positionMs: Long, durationMs: Long, modifier: Modifier = Modifier) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val remaining = (durationMs - positionMs).coerceAtLeast(0L)
    val endMs = nowMs + remaining
    val shadow = Shadow(color = Color.Black, blurRadius = 8f)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = formatClock(nowMs),
            style = MaterialTheme.typography.headlineSmall.copy(shadow = shadow),
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Конец в ${formatClock(endMs)}",
            style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow),
            color = Color.White.copy(alpha = 0.85f),
        )
    }
}

private fun formatClock(timeMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timeMs))

/** Нижняя панель управления встроенным плеером в «Современном» скине (D-Pad и сенсор). */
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
    onToggleSkin: () -> Unit,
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
            PillButton("Скин: BS.Player", onToggleSkin)
            PillButton("Выход", onExit)
        }
    }
}

/**
 * Нижняя консоль в «Ретро BS.Player» скине: голубой глянцевый градиент,
 * крупный блок Play слева, таймер, название, белая полоса перемотки и круглые кнопки.
 */
@Composable
fun RetroPlayerControls(
    title: String,
    subtitle: String?,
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
    onToggleSkin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0288D1))),
            )
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Мягкий верхний блик глянцевой панели.
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(Color.White.copy(alpha = 0.55f)),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Крупный тёмно-серебристый скруглённый блок Play.
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFEDEFF3), Color(0xFF9AA0AA))),
                    )
                    .border(2.dp, Color(0xFF5A5F68), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "▶ ToVi",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF14181D),
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${formatTime(positionMs)} / ${formatTime(durationMs)}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color(0xFF0E1319),
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF1B2733),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1B2733),
                        maxLines = 1,
                    )
                }
            }
        }
        SeekBarCore(
            positionMs = positionMs,
            durationMs = durationMs,
            onSeekTo = onSeekTo,
            accentColor = Color.White,
            trackColor = Color(0x55000000),
            thumbColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showEpisodeNav) {
                RetroRoundButton(icon = "⏮", onClick = onPrevious)
            }
            RetroRoundButton(
                icon = if (isPlaying) "⏸" else "▶",
                onClick = onTogglePlay,
                primary = true,
                modifier = Modifier.focusRequester(playFocus),
            )
            RetroRoundButton(icon = "⏹", onClick = onExit)
            if (showEpisodeNav) {
                RetroRoundButton(icon = "⏭", onClick = onNext)
            }
            Box(Modifier.weight(1f))
            RetroPillButton("Аудио", onAudio)
            RetroPillButton("Субтитры", onSubtitles)
            RetroPillButton("Скин: Современный", onToggleSkin)
        }
    }
}

/** Круглая глянцевая кнопка ретро-консоли с чёткой подсветкой фокуса. */
@Composable
private fun RetroRoundButton(
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(if (primary) 60.dp else 50.dp)
            .clip(CircleShape)
            .background(
                when {
                    focused -> Brush.verticalGradient(listOf(Color.White, Color.White))
                    primary -> Brush.verticalGradient(listOf(Color(0xFF2A313A), Color(0xFF11161C)))
                    else -> Brush.verticalGradient(listOf(Color(0xFF3A424D), Color(0xFF1A2027)))
                },
            )
            .border(2.dp, if (focused) Color(0xFFFFD54F) else Color(0x55FFFFFF), CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.titleLarge,
            color = if (focused) Color(0xFF10151B) else Color.White,
        )
    }
}

/** Компактная глянцевая кнопка-«таблетка» ретро-консоли. */
@Composable
private fun RetroPillButton(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color.White else Color(0x33000000))
            .border(1.dp, if (focused) Color(0xFFFFD54F) else Color(0x55FFFFFF), RoundedCornerShape(50))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (focused) Color(0xFF10151B) else Color.White,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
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

/** Полноширинная строка перемотки современного скина: время и оранжевая полоса. */
@Composable
private fun SeekRow(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var previewMs by remember { mutableStateOf<Long?>(null) }
    val shownMs = previewMs ?: positionMs
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatTime(shownMs),
                style = MaterialTheme.typography.bodyLarge,
                color = if (previewMs != null) AccentOrange else Color.White.copy(alpha = 0.85f),
                fontWeight = if (previewMs != null) FontWeight.Bold else FontWeight.Normal,
            )
            Text(
                text = formatTime(durationMs),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
        SeekBarCore(
            positionMs = positionMs,
            durationMs = durationMs,
            onSeekTo = onSeekTo,
            accentColor = AccentOrange,
            trackColor = Color(0x66FFFFFF),
            thumbColor = AccentOrange,
            onPreviewChange = { previewMs = it },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Ядро ползунка перемотки: одиночное нажатие — шаг 10 с, удержание — плавное движение
 * с мягким разгоном и фиксированной базовой скоростью. Реальный seekTo() — по отпусканию.
 */
@Composable
private fun SeekBarCore(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    accentColor: Color,
    trackColor: Color,
    thumbColor: Color,
    modifier: Modifier = Modifier,
    onPreviewChange: ((Long?) -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    var previewMs by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    var holdJob by remember { mutableStateOf<Job?>(null) }

    fun setPreview(value: Long?) {
        previewMs = value
        onPreviewChange?.invoke(value)
    }

    // Предпросмотр сбрасывается, когда реальная позиция догнала перемотанную цель.
    LaunchedEffect(positionMs, previewMs) {
        val target = previewMs ?: return@LaunchedEffect
        if (abs(positionMs - target) < 1_500L) setPreview(null)
    }

    fun commit() {
        holdJob?.cancel()
        holdJob = null
        previewMs?.let(onSeekTo)
    }

    val shownMs = previewMs ?: positionMs
    val fraction = if (durationMs > 0) (shownMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                val left = event.key == Key.DirectionLeft
                val right = event.key == Key.DirectionRight
                if (!left && !right) return@onPreviewKeyEvent false
                val dir = if (left) -1L else 1L
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            val base = previewMs ?: positionMs
                            setPreview((base + dir * SEEK_STEP_MS).coerceIn(0L, durationMs.coerceAtLeast(0L)))
                            holdJob?.cancel()
                            holdJob = scope.launch {
                                delay(HOLD_DELAY_MS)
                                var elapsed = 0L
                                while (true) {
                                    delay(HOLD_TICK_MS)
                                    elapsed += HOLD_TICK_MS
                                    val factor = (elapsed.toFloat() / HOLD_RAMP_MS).coerceIn(0f, 1f)
                                    val step = (HOLD_BASE_STEP_MS * factor).toLong()
                                    val current = previewMs ?: positionMs
                                    setPreview((current + dir * step).coerceIn(0L, durationMs.coerceAtLeast(0L)))
                                }
                            }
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
                        setPreview(null)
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
                .background(trackColor),
        )
        Box(
            Modifier.width(width * fraction).height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accentColor),
        )
        Box(
            Modifier
                .offset(x = (width * fraction) - 10.dp)
                .size(if (focused) 22.dp else 18.dp)
                .clip(CircleShape)
                .background(if (focused) Color.White else thumbColor),
        )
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
