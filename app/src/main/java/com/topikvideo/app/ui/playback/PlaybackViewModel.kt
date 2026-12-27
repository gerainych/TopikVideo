package com.topikvideo.app.ui.playback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.topikvideo.app.data.magnet.MagnetLink
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.PlaybackSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data object Preparing : PlaybackState
    data class Ready(val playback: ActivePlayback) : PlaybackState
    data class Failed(val message: String) : PlaybackState
}

/** Общая для всех экранов подготовка потока: торрент → локальный URL → запись в истории. */
class PlaybackViewModel : ViewModel() {

    private val _state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    /** Последний запущенный поток для встроенного и внешнего плееров. */
    var active: ActivePlayback? = null
        private set

    private var job: Job? = null
    private var infoHash: String? = null
    private var externalHash: String? = null

    fun playMagnet(input: String, title: String? = null) {
        val magnet = MagnetLink.parse(input)
        if (magnet == null) {
            _state.value = PlaybackState.Failed("Некорректная magnet-ссылка")
            return
        }
        play(PlayRequest(PlaybackSource.Magnet(magnet.uri), title = title ?: magnet.displayName))
    }

    fun play(request: PlayRequest) {
        job?.cancel()
        _state.value = PlaybackState.Preparing
        job = viewModelScope.launch {
            runCatching { prepare(request) }
                .onSuccess { playback ->
                    active = playback
                    _state.value = PlaybackState.Ready(playback)
                }
                .onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    release()
                    _state.value = PlaybackState.Failed(error.message ?: "Не удалось открыть видео")
                }
        }
    }

    private suspend fun prepare(request: PlayRequest): ActivePlayback {
        // Онлайн-поток (.m3u8/.mp4) играется напрямую, минуя торрент-движок.
        if (request.source is PlaybackSource.Online) return prepareOnline(request)
        val mode = AppGraph.settingsRepository.settings.first().torrentEngine
        val playback = if (mode == TorrentEngineType.EXTERNAL) {
            prepareExternal(request)
        } else {
            prepareInternal(request)
        }
        // Защита от UnrecognizedInputFormatException: убеждаемся, что сервер отдаёт видео,
        // а не HTML/пустой ответ, ещё до запуска плеера.
        ensureStreamPlayable(playback.url)
        return playback
    }

    /** Проверяет доступность потока; при неготовом/нерабочем сервере — понятная ошибка. */
    private suspend fun ensureStreamPlayable(url: String) {
        if (AppGraph.streamProbe.isVideoStream(url)) return
        throw IllegalStateException(STREAM_UNAVAILABLE_MESSAGE)
    }

    /** Прямой онлайн-поток: готовим ссылку без TorrServer и локального сервера. */
    private suspend fun prepareOnline(request: PlayRequest): ActivePlayback {
        val online = request.source as PlaybackSource.Online
        val title = request.media?.title ?: request.title ?: "Онлайн-поток"
        val historyEntry = request.historyEntry("online-${online.url.hashCode()}", title)
        val entry = AppGraph.historyRepository.markStarted(historyEntry)
        val player = request.player ?: AppGraph.settingsRepository.settings.first().preferredPlayer
        val saved = resumePosition(request, entry.positionMs)
        return ActivePlayback(
            url = online.url,
            title = entry.title,
            historyKey = entry.key,
            startPositionMs = request.startPositionMs ?: saved,
            player = player,
            internalEngine = false,
            tmdbId = request.media?.id,
            mediaType = request.media?.type,
            season = request.episode?.season ?: 0,
            episode = request.episode?.episode ?: 0,
        )
    }

    /** Внешний TorrServer: добавляем раздачу и получаем готовую прямую ссылку. */
    private suspend fun prepareExternal(request: PlayRequest): ActivePlayback {
        val title = request.media?.title ?: request.title
        val stream = AppGraph.playbackStarter.startExternal(request.source, request.episode, title).getOrThrow()
        if (externalHash != null && externalHash != stream.hash) release()
        externalHash = stream.hash
        AppGraph.sessions.trackExternalStream(stream.hash)

        val entry = AppGraph.historyRepository.markStarted(request.historyEntry(stream.hash, stream.fileName))
        val player = request.player ?: AppGraph.settingsRepository.settings.first().preferredPlayer
        val saved = resumePosition(request, entry.positionMs)
        val startPosition = request.startPositionMs ?: saved
        return ActivePlayback(
            url = stream.url,
            title = entry.title,
            historyKey = entry.key,
            startPositionMs = startPosition,
            player = player,
            tmdbId = request.media?.id,
            mediaType = request.media?.type,
            season = request.episode?.season ?: 0,
            episode = request.episode?.episode ?: 0,
        )
    }

    /** Встроенный libtorrent4j: ждём появления потока в локальном HTTP-сервере. */
    private suspend fun prepareInternal(request: PlayRequest): ActivePlayback = coroutineScope {
        val engine = AppGraph.sessions.ensureInternalStreaming()
        val rejected = MutableStateFlow(emptySet<String>())
        val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
            engine.rejected.collect { hash -> rejected.update { it + hash } }
        }
        val hash = AppGraph.playbackStarter.start(request.source, request.episode).getOrThrow()
        // Предыдущая раздача не должна отнимать скорость у новой; ту же самую не перезапускаем.
        if (infoHash != hash) release()
        infoHash = hash
        val ready = withTimeoutOrNull(PREPARE_TIMEOUT_MS) {
            combine(AppGraph.streamRegistry.streams, rejected) { streams, bad ->
                check(hash !in bad) { "В этой раздаче нет видео. Выберите другой вариант." }
                streams[hash]
            }.first { it != null }
        } ?: error("Не удалось начать загрузку. Выберите другой вариант.")
        watcher.cancel()

        val entry = AppGraph.historyRepository.markStarted(request.historyEntry(hash, ready.fileName))
        val player = request.player ?: AppGraph.settingsRepository.settings.first().preferredPlayer
        val saved = resumePosition(request, entry.positionMs)
        val startPosition = request.startPositionMs ?: saved
        ActivePlayback(
            url = ready.url,
            title = entry.title,
            historyKey = entry.key,
            startPositionMs = startPosition,
            player = player,
            internalEngine = true,
            tmdbId = request.media?.id,
            mediaType = request.media?.type,
            season = request.episode?.season ?: 0,
            episode = request.episode?.episode ?: 0,
        )
    }

    /** Позиция для продолжения: по tmdbId из Room, иначе — из истории (magnet). */
    private suspend fun resumePosition(request: PlayRequest, fallback: Long): Long {
        val tmdbId = request.media?.id ?: return fallback
        val stored = AppGraph.historyRepository.resumePosition(
            tmdbId = tmdbId,
            season = request.episode?.season ?: 0,
            episode = request.episode?.episode ?: 0,
        )
        return if (stored > 0) stored else fallback
    }

    /** Ready обработан (плеер открыт) или сообщение об ошибке закрыто. */
    fun consume() {
        _state.value = PlaybackState.Idle
    }

    fun cancel() {
        job?.cancel()
        release()
        consume()
    }

    /** Плеер выбран в диалоге: фиксируем выбор в текущем сеансе. */
    fun resolvePlayer(type: PlayerType): ActivePlayback? {
        val current = active ?: return null
        val updated = current.copy(player = type)
        active = updated
        return updated
    }

    fun onExternalResult(positionMs: Long, durationMs: Long) {
        val current = active ?: return
        AppGraph.appScope.launch {
            AppGraph.historyRepository.updateProgress(current.historyKey, positionMs, durationMs)
            current.tmdbId?.let { tmdbId ->
                AppGraph.historyRepository.saveWatchProgress(
                    tmdbId = tmdbId,
                    season = current.season,
                    episode = current.episode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                )
            }
        }
    }

    private fun release() {
        infoHash?.let(AppGraph.sessions::releaseStream)
        infoHash = null
        externalHash?.let(AppGraph.sessions::releaseExternalStream)
        externalHash = null
    }

    private companion object {
        const val PREPARE_TIMEOUT_MS = 90_000L

        /** Понятное сообщение вместо падения плеера на нерабочем торрент-сервере. */
        const val STREAM_UNAVAILABLE_MESSAGE =
            "Локальный торрент-сервер не запущен. Установите или запустите TorrServer в настройках проигрывателя"
    }
}
