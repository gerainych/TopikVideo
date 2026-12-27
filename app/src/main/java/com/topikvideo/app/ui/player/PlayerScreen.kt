package com.topikvideo.app.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.topikvideo.app.data.settings.PlayerSkin
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.log.ErrorLogManager
import com.topikvideo.app.ui.components.MessageView
import com.topikvideo.app.ui.playback.ActivePlayback
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.voice.VoiceCommand
import com.topikvideo.app.ui.voice.rememberVoiceInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SAVE_INTERVAL_MS = 10_000L
private const val SEEK_STEP_MS = 10_000L
private const val OVERLAY_HIDE_MS = 5_000L
/** Ориентировочное время набора индикатора загрузки до 95%. */
private const val LOAD_RAMP_MS = 5_000

private enum class TrackPanelKind { AUDIO, TEXT }

/** Плеер и его TrackSelector создаются вместе, чтобы selector не инициализировался повторно. */
private class PlayerBundle(val player: ExoPlayer, val selector: DefaultTrackSelector)

/** Встроенный плеер на Media3 ExoPlayer: продолжение просмотра, D-Pad, дорожки MKV. */
@Composable
fun PlayerScreen(
    playback: ActivePlayback,
    audioLanguage: String,
    onEnded: () -> Unit,
    onNextEpisode: () -> Unit,
    onPreviousEpisode: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    // DefaultTrackSelector создаётся строго внутри того же remember, что и ExoPlayer:
    // один selector не инициализируется повторно при рекомпозиции Compose.
    val bundle = remember(playback.url) {
        val selector = DefaultTrackSelector(context)
        // HTTP-источник с увеличенными таймаутами и редиректами между протоколами (TorrServer/онлайн).
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(30_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val player = ExoPlayer.Builder(context)
            .setTrackSelector(selector)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                setMediaItem(MediaItem.fromUri(playback.url), playback.startPositionMs.coerceAtLeast(0L))
                prepare()
                playWhenReady = true
            }
        PlayerBundle(player, selector)
    }
    val player = bundle.player
    val selector = bundle.selector
    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    var controlsVisible by remember { mutableStateOf(false) }
    // Тикает при взаимодействии — сбрасывает таймер автоскрытия оверлея.
    var controlsTick by remember { mutableIntStateOf(0) }
    var panel by remember { mutableStateOf<TrackPanelKind?>(null) }
    var tracksVersion by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(playback.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var failed by remember { mutableStateOf(false) }
    var autoTrackApplied by remember { mutableStateOf(false) }
    // Кольцевой индикатор загрузки/буферизации.
    var showLoading by remember { mutableStateOf(true) }
    var loadingProgress by remember { mutableIntStateOf(0) }
    // Скин оверлея плеера (Современный / Ретро BS.Player).
    val skin by produceState(PlayerSkin.MODERN) {
        AppGraph.playerSkin().collect { value = it }
    }

    // Голосовая перемотка по русским командам прямо во встроенном плеере.
    val voice = rememberVoiceInput { spoken ->
        when (val command = VoiceCommand.parse(spoken)) {
            is VoiceCommand.SeekTo -> {
                val duration = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                player.seekTo(command.positionMs.coerceIn(0L, duration))
            }
            is VoiceCommand.SeekBy -> {
                val duration = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                player.seekTo((player.currentPosition + command.deltaMs).coerceIn(0L, duration))
            }
            null -> Unit
        }
    }

    fun saveProgress() {
        val position = player.currentPosition
        val duration = player.duration
        if (position < 0 || duration <= 0) return
        AppGraph.appScope.launch {
            AppGraph.historyRepository.updateProgress(playback.historyKey, position, duration)
            playback.tmdbId?.let { tmdbId ->
                AppGraph.historyRepository.saveWatchProgress(
                    tmdbId = tmdbId,
                    season = playback.season,
                    episode = playback.episode,
                    positionMs = position,
                    durationMs = duration,
                )
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        val duration = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0L, duration))
    }

    fun seekTo(positionMs: Long) {
        val duration = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        player.seekTo(positionMs.coerceIn(0L, duration))
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun toggleSkin() {
        val next = if (skin == PlayerSkin.RETRO) PlayerSkin.MODERN else PlayerSkin.RETRO
        AppGraph.appScope.launch { AppGraph.settingsRepository.setPlayerSkin(next) }
    }

    fun exitPlayer() {
        controlsVisible = false
        panel = null
        onBack()
    }

    DisposableEffect(player) {
        var retryAttempts = 0
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Сетевой таймаут/Source error: до 2 автоповторов, не прерывая индикатор загрузки.
                val networkish = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                    error.cause is java.io.IOException
                if (networkish && retryAttempts < 2) {
                    retryAttempts++
                    ErrorLogManager.log("player", "Сетевой сбой, повтор $retryAttempts/2", error)
                    showLoading = true
                    AppGraph.appScope.launch {
                        delay(1500L)
                        player.prepare()
                        player.play()
                    }
                    return
                }
                failed = true
                ErrorLogManager.log("player", "Ошибка воспроизведения", error)
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                tracksVersion++
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        loadingProgress = 100
                        showLoading = false
                    }
                    Player.STATE_BUFFERING, Player.STATE_IDLE -> {
                        loadingProgress = 0
                        showLoading = true
                    }
                }
                if (playbackState == Player.STATE_ENDED) {
                    saveProgress()
                    onEnded()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            saveProgress()
            player.removeListener(listener)
            player.release()
            AppGraph.sessions.endPlayback(context)
        }
    }

    // Плавный набор индикатора загрузки 0→95% с учётом реального bufferedPercentage.
    LaunchedEffect(showLoading) {
        if (!showLoading) return@LaunchedEffect
        var elapsed = 0
        while (elapsed < LOAD_RAMP_MS) {
            delay(50L)
            elapsed += 50
            val timePct = (elapsed.toFloat() / LOAD_RAMP_MS * 95f).toInt()
            val bufPct = player.bufferedPercentage.coerceIn(0, 100)
            loadingProgress = maxOf(timePct, bufPct).coerceIn(0, 95)
        }
    }

    // Автовыбор аудиодорожки, совпадающей с выбранным языком озвучки.
    LaunchedEffect(tracksVersion, audioLanguage) {
        if (!autoTrackApplied && player.currentTracks.groups.isNotEmpty()) {
            VoiceTrackSelector.pick(player, selector, audioLanguage)
            autoTrackApplied = true
        }
    }

    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0 } ?: 0L
            delay(500L)
        }
    }
    LaunchedEffect(player) {
        while (true) {
            delay(SAVE_INTERVAL_MS)
            saveProgress()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        player.pause()
        saveProgress()
    }

    LaunchedEffect(controlsVisible, panel) {
        if (controlsVisible && panel == null) {
            runCatching { playFocus.requestFocus() }
        } else if (!controlsVisible) {
            runCatching { rootFocus.requestFocus() }
        }
    }
    LaunchedEffect(Unit) { runCatching { rootFocus.requestFocus() } }

    // Автоскрытие оверлея через 5 секунд бездействия.
    LaunchedEffect(controlsVisible, panel, controlsTick) {
        if (controlsVisible && panel == null) {
            delay(OVERLAY_HIDE_MS)
            controlsVisible = false
        }
    }

    BackHandler {
        when {
            panel != null -> panel = null
            controlsVisible -> controlsVisible = false
            else -> exitPlayer()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val voiceKey = code == android.view.KeyEvent.KEYCODE_SEARCH ||
                    code == android.view.KeyEvent.KEYCODE_VOICE_ASSIST ||
                    code == android.view.KeyEvent.KEYCODE_ASSIST
                if (voiceKey && event.type == KeyEventType.KeyDown) {
                    voice.start()
                    return@onPreviewKeyEvent true
                }
                if (controlsVisible || panel != null || event.type != KeyEventType.KeyDown) {
                    // Виден оверлей: клавиши обрабатывает сфокусированная кнопка.
                    if (controlsVisible || panel != null) controlsTick++
                    return@onPreviewKeyEvent false
                }
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.MediaPlayPause -> {
                        // Первое ОК скрытого оверлея только показывает HUD и фокусирует «Пауза/Плей».
                        controlsVisible = true
                        true
                    }
                    Key.DirectionLeft, Key.MediaRewind -> {
                        seekBy(-SEEK_STEP_MS)
                        true
                    }
                    Key.DirectionRight, Key.MediaFastForward -> {
                        seekBy(SEEK_STEP_MS)
                        true
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        controlsVisible = true
                        true
                    }
                    else -> false
                }
            },
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    useController = false
                    keepScreenOn = true
                    isFocusable = false
                    isFocusableInTouchMode = false
                }
            },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )

        if (controlsVisible && !failed) {
            val isSeries = playback.mediaType == MediaType.TV
            val subtitle = if (isSeries && playback.season > 0) {
                "Сезон ${playback.season}, Серия ${playback.episode}"
            } else {
                null
            }
            if (skin == PlayerSkin.RETRO) {
                PlayerClock(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                )
                RetroPlayerControls(
                    title = playback.title,
                    subtitle = subtitle,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    playFocus = playFocus,
                    showEpisodeNav = isSeries,
                    onExit = ::exitPlayer,
                    onTogglePlay = ::togglePlay,
                    onSeekTo = ::seekTo,
                    onPrevious = onPreviousEpisode,
                    onNext = onNextEpisode,
                    onAudio = { panel = TrackPanelKind.AUDIO },
                    onSubtitles = { panel = TrackPanelKind.TEXT },
                    onToggleSkin = ::toggleSkin,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else {
                PlayerTitleBar(
                    title = playback.title,
                    subtitle = subtitle,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                PlayerClock(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                )
                PlayerControls(
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    playFocus = playFocus,
                    showEpisodeNav = isSeries,
                    onExit = ::exitPlayer,
                    onTogglePlay = ::togglePlay,
                    onSeekTo = ::seekTo,
                    onPrevious = onPreviousEpisode,
                    onNext = onNextEpisode,
                    onAudio = { panel = TrackPanelKind.AUDIO },
                    onSubtitles = { panel = TrackPanelKind.TEXT },
                    onToggleSkin = ::toggleSkin,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        // Кольцевой индикатор загрузки/буферизации по центру экрана.
        if (showLoading && !failed) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { loadingProgress / 100f },
                        modifier = Modifier.size(130.dp),
                        color = TopikColors.Accent,
                        trackColor = Color(0x33FFFFFF),
                        strokeWidth = 5.dp,
                    )
                    Text(
                        text = "$loadingProgress%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        val currentPanel = panel
        if (currentPanel != null) {
            val audio = remember(tracksVersion, currentPanel) { PlayerTracks.audio(player) }
            val text = remember(tracksVersion, currentPanel) { PlayerTracks.text(player) }
            val rows = when (currentPanel) {
                TrackPanelKind.AUDIO -> audio.map { TrackRow(it.label, it.selected) }
                TrackPanelKind.TEXT -> buildList {
                    val disabled = PlayerTracks.subtitlesDisabled(player) || text.none { it.selected }
                    add(TrackRow("Выкл", disabled))
                    text.forEach { add(TrackRow(it.label, it.selected)) }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                TrackPanel(
                    title = if (currentPanel == TrackPanelKind.AUDIO) "Аудиодорожка" else "Субтитры",
                    rows = rows,
                    emptyText = if (currentPanel == TrackPanelKind.AUDIO) {
                        "Аудиодорожки не найдены"
                    } else {
                        "Субтитры не найдены"
                    },
                    onPick = { index ->
                        when (currentPanel) {
                            TrackPanelKind.AUDIO -> PlayerTracks.select(
                                player, selector, C.TRACK_TYPE_AUDIO, audio.getOrNull(index),
                            )
                            TrackPanelKind.TEXT -> PlayerTracks.select(
                                player,
                                selector,
                                C.TRACK_TYPE_TEXT,
                                if (index == 0) null else text.getOrNull(index - 1),
                            )
                        }
                        tracksVersion++
                        panel = null
                    },
                    onDismiss = { panel = null },
                )
            }
        }

        if (failed) {
            MessageView(
                text = "Не удалось воспроизвести видео. Попробуйте открыть его во Vimu Player.",
                actionLabel = "Назад",
                onAction = ::exitPlayer,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}
