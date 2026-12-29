package com.topikvideo.app.di

import android.content.Context
import android.util.Log
import coil.Coil
import com.topikvideo.app.data.history.FavoritesRepository
import com.topikvideo.app.data.history.HistoryDatabase
import com.topikvideo.app.data.history.HistoryRepository
import com.topikvideo.app.data.history.UserBackupManager
import com.topikvideo.app.data.media.MediaRepository
import com.topikvideo.app.data.online.OnlineStreamRepository
import com.topikvideo.app.data.playback.ExternalTorrServerClient
import com.topikvideo.app.data.playback.PlaybackStarter
import com.topikvideo.app.data.playback.StreamAvailabilityProbe
import com.topikvideo.app.data.playback.StreamRegistry
import com.topikvideo.app.data.playback.TorrentFileFetcher
import com.topikvideo.app.data.settings.AppLanguage
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.data.settings.PlayerSkin
import com.topikvideo.app.data.settings.SettingsRepository
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.data.tmdb.TmdbClient
import com.topikvideo.app.data.tmdb.TmdbDataSource
import com.topikvideo.app.data.tmdb.TmdbDiagnostics
import com.topikvideo.app.data.torznab.SourceAggregator
import com.topikvideo.app.data.torznab.TorznabClient
import com.topikvideo.app.data.trackers.TrackersRepository
import com.topikvideo.app.stream.LocalStreamServer
import com.topikvideo.app.torrent.TorrServerBinaryManager
import com.topikvideo.app.torrent.TorrentEngineManager
import com.topikvideo.app.torrent.TorrentEngineState
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Ручная DI-точка сборки зависимостей приложения (без сторонних DI-фреймворков).
 * Инициализируется один раз из [com.topikvideo.app.TopikVideoApp].
 */
object AppGraph {

    private const val TAG = "AppGraph"
    private val initLock = Any()

    @Volatile
    private var initialized = false

    lateinit var appScope: CoroutineScope
        private set
    lateinit var appContext: Context
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var trackersRepository: TrackersRepository
        private set
    lateinit var externalTorrServerClient: ExternalTorrServerClient
        private set
    lateinit var mediaRepository: MediaRepository
        private set
    lateinit var playbackStarter: PlaybackStarter
        private set
    lateinit var streamProbe: StreamAvailabilityProbe
        private set
    lateinit var onlineStreamRepository: OnlineStreamRepository
        private set
    lateinit var historyRepository: HistoryRepository
        private set
    lateinit var favoritesRepository: FavoritesRepository
        private set
    lateinit var sessions: PlaybackSessions
        private set
    val streamRegistry = StreamRegistry()

    /** Состояние движка доступно UI без создания самого движка. */
    val engineState = MutableStateFlow(TorrentEngineState())

    /** Создаётся только при первом обращении — в режиме TorrServer не используется вовсе. */
    private val engine = lazy {
        TorrentEngineManager(trackersRepository, engineState).apply { onStreamReady = sessions::registerStream }
    }

    fun init(context: Context) {
        if (initialized) return
        synchronized(initLock) {
            if (initialized) return
            val appContext = context.applicationContext
            this.appContext = appContext
            com.topikvideo.app.log.ErrorLogManager.install(appContext)
            val downloadDir = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
            val errorHandler = CoroutineExceptionHandler { _, error -> Log.e(TAG, "Ошибка фоновой задачи", error) }

            appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + errorHandler)
            settingsRepository = SettingsRepository(appContext)
            trackersRepository = TrackersRepository(appContext, NetworkModule.okHttpClient)
            val currentSettings = suspend { settingsRepository.settings.first() }
            externalTorrServerClient = ExternalTorrServerClient(
                httpClient = NetworkModule.okHttpClient,
                localHttpClient = NetworkModule.localOkHttpClient,
                // Встроенный движок отдаёт поток бинарником TorrServer на 127.0.0.1:8091;
                // внешний режим использует адрес из настроек.
                baseUrlProvider = {
                    val settings = currentSettings()
                    if (settings.torrentEngine == TorrentEngineType.INTERNAL) {
                        AppSettings.DEFAULT_TORRSERVER_URL
                    } else {
                        settings.torrServerUrl
                    }
                },
                json = NetworkModule.json,
            )
            sessions = PlaybackSessions(
                scope = appScope,
                engine = engine,
                server = LocalStreamServer(),
                streams = streamRegistry,
                torrServer = externalTorrServerClient,
                temporaryDirs = listOf(File(appContext.cacheDir, "torrents"), downloadDir),
            )
            Coil.setImageLoader(ImageLoaderFactory.create(appContext, InterfaceMode.PERFORMANCE))

            // TMDB-запросы идут через общий OkHttpClient: авторизацию (Bearer) подставляет
            // прокси-воркер, приложение не добавляет заголовок Authorization.
            val tmdbClient = TmdbClient(
                httpClient = NetworkModule.okHttpClient,
                json = NetworkModule.json,
                apiServer = { currentSettings().tmdbApiUrl },
            )
            val torrentFetcher = TorrentFileFetcher(NetworkModule.okHttpClient, appContext.cacheDir)
            val torznabClient = TorznabClient(NetworkModule.okHttpClient, currentSettings)
            mediaRepository = MediaRepository(
                tmdb = TmdbDataSource(
                    apiProvider = tmdbClient::api,
                    apiKey = { currentSettings().tmdbApiKey },
                    imageServer = { currentSettings().tmdbImageUrl },
                    // Язык каталога зафиксирован (ru-RU): без принудительного перевода интерфейса
                    // и региональных подстановок, чтобы поиск всегда шёл по русским названиям.
                    language = { AppLanguage.RUSSIAN.tmdbLanguage },
                ),
                torznab = torznabClient,
                aggregator = SourceAggregator(
                    httpClient = NetworkModule.okHttpClient,
                    json = NetworkModule.json,
                    trackers = { trackersRepository.cachedOrDefaults() },
                    torznab = torznabClient,
                    settings = currentSettings,
                ),
                settings = currentSettings,
            )
            playbackStarter = PlaybackStarter(
                engine = engine,
                fetcher = torrentFetcher,
                downloadDir = downloadDir,
                external = externalTorrServerClient,
            )
            streamProbe = StreamAvailabilityProbe(
                httpClient = NetworkModule.okHttpClient,
                localHttpClient = NetworkModule.localOkHttpClient,
            )
            onlineStreamRepository = OnlineStreamRepository(
                context = appContext,
                httpClient = NetworkModule.okHttpClient,
                json = NetworkModule.json,
            )
            val historyDatabase = HistoryDatabase.create(appContext)
            historyRepository = HistoryRepository(historyDatabase.historyDao())
            favoritesRepository = FavoritesRepository(historyDatabase.favoritesDao())
            startUserBackup()
            initialized = true
        }
    }

    /** Выбранный режим интерфейса; при ошибке чтения настроек — «Производительность». */
    fun interfaceMode(): Flow<InterfaceMode> = settingsRepository.settings
        .map { it.interfaceMode }
        .distinctUntilChanged()
        .catch { error ->
            Log.e(TAG, "Не удалось прочитать режим интерфейса", error)
            emit(InterfaceMode.PERFORMANCE)
        }

    /** Масштаб интерфейса в процентах; при ошибке чтения настроек — 100%. */
    fun uiScalePercent(): Flow<Int> = settingsRepository.settings
        .map { it.uiScalePercent }
        .distinctUntilChanged()
        .catch { error ->
            Log.e(TAG, "Не удалось прочитать масштаб интерфейса", error)
            emit(AppSettings.DEFAULT_UI_SCALE)
        }

    /** Язык интерфейса; при ошибке чтения — русский. */
    fun uiLanguage(): Flow<AppLanguage> = settingsRepository.settings
        .map { it.uiLanguage }
        .distinctUntilChanged()
        .catch { error ->
            Log.e(TAG, "Не удалось прочитать язык интерфейса", error)
            emit(AppLanguage.DEFAULT)
        }

    /** Стиль кнопок интерфейса; при ошибке чтения — «Современный». */
    fun buttonStyle(): Flow<ButtonStyle> = settingsRepository.settings
        .map { it.buttonStyle }
        .distinctUntilChanged()
        .catch { error ->
            Log.e(TAG, "Не удалось прочитать стиль кнопок", error)
            emit(ButtonStyle.MODERN)
        }

    /** Скин оверлея встроенного плеера; при ошибке чтения — «Современный». */
    fun playerSkin(): Flow<PlayerSkin> = settingsRepository.settings
        .map { it.playerSkin }
        .distinctUntilChanged()
        .catch { error ->
            Log.e(TAG, "Не удалось прочитать скин плеера", error)
            emit(PlayerSkin.MODERN)
        }

    /**
     * JSON-бэкап истории просмотра (тайм-кодов) и избранного: сначала восстанавливаем при пустой
     * базе, затем пишем файл при каждом изменении таблиц — данные переживают обновление приложения.
     */
    private fun startUserBackup() {
        val backup = UserBackupManager(appContext)
        appScope.launch {
            backup.restoreIfNeeded(historyRepository, favoritesRepository)
            combine(
                historyRepository.watchHistory,
                historyRepository.watchProgress,
                favoritesRepository.favorites,
            ) { watch, progress, favorites -> Triple(watch, progress, favorites) }
                .collect { (watch, progress, favorites) -> backup.write(watch, progress, favorites) }
        }
    }

    /** Фоновые задачи старта. Торрент-движок и локальный сервер здесь не запускаются. */
    fun startBackgroundServices() {
        // Диагностический запрос к TMDB (эталонный movie/550) — результат попадёт на экран ошибки.
        launchSafely("проверка сети") { TmdbDiagnostics.runStartupProbe(NetworkModule.okHttpClient) }
        launchSafely("трекеры") { trackersRepository.refreshIfNeeded() }
        // Встроенный движок: заранее поднимаем бинарник TorrServer на 127.0.0.1:8091.
        launchSafely("встроенный торрент-движок") {
            if (settingsRepository.settings.first().torrentEngine == TorrentEngineType.INTERNAL) {
                TorrServerBinaryManager.ensureRunning(appContext, NetworkModule.localOkHttpClient)
            }
        }
        launchSafely("загрузчик картинок") {
            interfaceMode().collect { mode ->
                val previous = Coil.imageLoader(appContext)
                Coil.setImageLoader(ImageLoaderFactory.create(appContext, mode))
                previous.memoryCache?.clear()
            }
        }
    }

    private fun launchSafely(name: String, block: suspend () -> Unit) {
        appScope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e(TAG, "Стартовая задача «$name» не выполнена", error)
            }
        }
    }
}
