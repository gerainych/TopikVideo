package com.topikvideo.app.torrent

import android.util.Log
import com.topikvideo.app.data.trackers.TrackersRepository
import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.stream.StreamDescriptor
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AnnounceEntry
import org.libtorrent4j.SessionHandle
import org.libtorrent4j.SessionManager
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo

/**
 * Управление P2P-движком libtorrent4j.
 *
 * - Инициализация сессии с DHT (см. [TorrentSessionFactory.DHT_BOOTSTRAP_NODES]).
 * - Загрузка/кэширование списка трекеров ([TrackersRepository]) и применение их к новым торрентам.
 * - Последовательное скачивание с приоритетом первых и последних кусков основного файла
 *   ([TorrentStreamingPriorities]).
 * - По готовности метаданных отдаёт [StreamDescriptor] в [onStreamReady] для локального стриминга.
 */
class TorrentEngineManager(
    private val trackersRepository: TrackersRepository,
    private val _state: MutableStateFlow<TorrentEngineState> = MutableStateFlow(TorrentEngineState()),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val startMutex = Mutex()

    @Volatile
    private var session: SessionManager? = null

    /** info-hash (hex) → handle активного торрента. */
    private val handlers = ConcurrentHashMap<String, TorrentHandle>()

    /** info-hash'и, для которых уже сформирован и передан поток. */
    private val preparedStreams = ConcurrentHashMap.newKeySet<String>()

    /** info-hash → серия, файл которой нужно открыть из сезонной раздачи. */
    private val wantedEpisodes = ConcurrentHashMap<String, EpisodeRef>()

    private val knownTrackers = AtomicReference<List<String>>(emptyList())

    val state: StateFlow<TorrentEngineState> = _state.asStateFlow()

    private val _rejected = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** info-hash'и торрентов, удалённых из-за отсутствия видеофайлов. */
    val rejected: SharedFlow<String> = _rejected.asSharedFlow()

    /** Колбэк вызывается из фонового потока, когда основной файл торрента готов к стримингу. */
    @Volatile
    var onStreamReady: ((StreamDescriptor) -> Unit)? = null

    private val alertRouter = TorrentAlertRouter(
        onAdded = ::handleAdded,
        onMetadata = ::handleMetadata,
        onFinished = ::handleFinished,
        onError = { message -> Log.w(TAG, "Ошибка добавления торрента: $message") },
    )

    // ------------------------------------------------------------------ lifecycle

    /** Запускает сессию libtorrent. Повторный вызов возвращает успех без перезапуска. */
    suspend fun start(): Result<Unit> = startMutex.withLock {
        if (session?.isRunning == true) return@withLock Result.success(Unit)
        _state.value = TorrentEngineState(status = EngineStatus.STARTING)

        val result = runCatching {
            val trackers = runCatching { trackersRepository.refreshIfNeeded() }
                .getOrElse { trackersRepository.cachedOrDefaults() }
            knownTrackers.set(trackers)
            val manager = withContext(ioDispatcher) { TorrentSessionFactory.create(alertRouter) }
            session = manager
        }

        result.fold(
            onSuccess = {
                _state.value = TorrentEngineState(
                    status = EngineStatus.RUNNING,
                    listenPort = TorrentSessionFactory.listenPort(session!!),
                )
                Log.i(TAG, "Torrent-движок запущен (трекеров: ${knownTrackers.get().size})")
            },
            onFailure = { error ->
                Log.e(TAG, "Не удалось запустить torrent-движок", error)
                runCatching { session?.stop() }
                session = null
                _state.value = TorrentEngineState(status = EngineStatus.ERROR, message = error.message)
            },
        )
        result
    }

    /** Останавливает сессию и освобождает ресурсы. */
    suspend fun shutdown() = startMutex.withLock {
        runCatching { session?.stop() }
        session = null
        handlers.clear()
        preparedStreams.clear()
        _state.value = TorrentEngineState(status = EngineStatus.STOPPED)
    }

    // ------------------------------------------------------------------ public API

    /**
     * Добавляет magnet-ссылку. Скачивание идёт последовательно; после получения метаданных
     * в [onStreamReady] будет передан основной файл для локального HTTP-сервера.
     * @return info-hash торрента в hex.
     */
    suspend fun addMagnet(
        magnet: String,
        saveDir: File,
        episode: EpisodeRef? = null,
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val manager = requireRunningSession()
            val trimmed = magnet.trim()
            require(trimmed.startsWith("magnet:", ignoreCase = true)) { "Ссылка не является magnet-ссылкой" }
            val parsed = AddTorrentParams.parseMagnetUri(trimmed)
            val hash = parsed.infoHashes.best.toHex()
            if (reuse(hash, episode)) return@runCatching hash
            ensureDirectory(saveDir)
            manager.download(trimmed, saveDir, TorrentFlags.SEQUENTIAL_DOWNLOAD)
            hash
        }
    }

    /** Добавляет торрент из файла `.torrent`. @return info-hash в hex. */
    suspend fun addTorrentFile(
        torrentFile: File,
        saveDir: File,
        episode: EpisodeRef? = null,
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val manager = requireRunningSession()
            require(torrentFile.isFile) { "Файл торрента не найден: ${torrentFile.absolutePath}" }
            val info = TorrentInfo(torrentFile)
            val hash = info.infoHash().toHex()
            if (reuse(hash, episode)) return@runCatching hash
            ensureDirectory(saveDir)
            manager.download(info, saveDir)
            hash
        }
    }

    /** Запоминает нужную серию; для уже добавленного торрента заново готовит поток. */
    private fun reuse(hash: String, episode: EpisodeRef?): Boolean {
        if (episode != null) wantedEpisodes[hash] = episode else wantedEpisodes.remove(hash)
        val handle = handlers[hash] ?: return false
        preparedStreams.remove(hash)
        prepareStreaming(handle)
        return true
    }

    fun findTorrent(infoHashHex: String): TorrentHandle? = handlers[infoHashHex]

    fun activeInfoHashes(): Set<String> = handlers.keys.toSet()

    /** Удаляет торрент из сессии; при [deleteFiles] = true удаляет и скачанные данные. */
    fun remove(infoHashHex: String, deleteFiles: Boolean = false) {
        val handle = handlers.remove(infoHashHex) ?: return
        preparedStreams.remove(infoHashHex)
        val manager = session ?: return
        runCatching {
            if (deleteFiles) manager.remove(handle, SessionHandle.DELETE_FILES) else manager.remove(handle)
        }.onFailure { Log.w(TAG, "Не удалось удалить торрент $infoHashHex", it) }
    }

    // ------------------------------------------------------------------ alerts

    private fun handleAdded(handle: TorrentHandle) {
        handlers[handle.infoHash().toHex()] = handle
        applyKnownTrackers(handle)
        val info = runCatching { handle.torrentFile() }.getOrNull()
        if (info != null && info.isValid) prepareStreaming(handle)
    }

    private fun handleMetadata(handle: TorrentHandle) {
        handlers[handle.infoHash().toHex()] = handle
        prepareStreaming(handle)
    }

    private fun handleFinished(handle: TorrentHandle) {
        Log.i(TAG, "Загрузка завершена: ${handle.infoHash().toHex()}")
    }

    /** Добавляет к торренту трекеры из кэша, которых в нём ещё нет. */
    private fun applyKnownTrackers(handle: TorrentHandle) {
        val trackers = knownTrackers.get()
        if (trackers.isEmpty()) return
        runCatching {
            val existing = handle.trackers().map { it.url() }.toSet()
            trackers.filterNot { it in existing }.forEach { url -> handle.addTracker(AnnounceEntry(url)) }
        }.onFailure { Log.w(TAG, "Не удалось применить список трекеров", it) }
    }

    /** Включает последовательную загрузку с приоритетом начала и конца основного файла. */
    private fun prepareStreaming(handle: TorrentHandle) {
        val hash = handle.infoHash().toHex()
        if (lacksVideo(handle)) {
            Log.w(TAG, "В раздаче нет видеофайлов: $hash")
            remove(hash, deleteFiles = true)
            _rejected.tryEmit(hash)
            return
        }
        runCatching { TorrentStreamingPriorities.apply(handle, wantedEpisodes[hash]) }
            .onFailure { Log.w(TAG, "Не удалось применить приоритеты потоковой загрузки", it) }

        if (!preparedStreams.add(hash)) return
        val descriptor = runCatching { TorrentStreamingPriorities.mainFile(handle, wantedEpisodes[hash]) }.getOrNull()
        if (descriptor == null) {
            preparedStreams.remove(hash)
            return
        }
        Log.i(TAG, "Поток подготовлен: ${descriptor.displayName} (${descriptor.length} байт)")
        runCatching { onStreamReady?.invoke(descriptor) }
            .onFailure { Log.w(TAG, "Обработчик onStreamReady завершился с ошибкой", it) }
    }

    private fun lacksVideo(handle: TorrentHandle): Boolean = runCatching {
        val info = handle.torrentFile()
        info != null && info.isValid && TorrentStreamingPriorities.findMainFileIndex(info.files()) < 0
    }.getOrDefault(false)

    private fun requireRunningSession(): SessionManager =
        session?.takeIf { it.isRunning } ?: error("Torrent-движок не запущен")

    private fun ensureDirectory(directory: File) {
        if (!directory.exists() && !directory.mkdirs()) {
            error("Не удалось создать папку загрузки: ${directory.absolutePath}")
        }
    }

    private companion object {
        const val TAG = "TorrentEngineManager"
    }
}
