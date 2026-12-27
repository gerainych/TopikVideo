package com.topikvideo.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.topikvideo.app.data.playback.ExternalTorrServerClient
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.report.ErrorReporter
import com.topikvideo.app.data.report.FeedbackReporter
import com.topikvideo.app.data.settings.AppLanguage
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.data.settings.JsParserConfig
import com.topikvideo.app.data.settings.Languages
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.data.settings.SettingsRepository
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.data.settings.TorrentSearchMode
import com.topikvideo.app.data.trackers.TrackersRepository
import com.topikvideo.app.data.update.ApkInstaller
import com.topikvideo.app.data.update.ComponentInstaller
import com.topikvideo.app.data.update.InstallableComponent
import com.topikvideo.app.data.update.StableReleaseFinder
import com.topikvideo.app.data.update.UpdateChecker
import com.topikvideo.app.data.update.UpdateStatus
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.di.NetworkErrorLog
import com.topikvideo.app.di.NetworkModule
import com.topikvideo.app.log.ErrorLogManager
import com.topikvideo.app.torrent.EngineStatus
import com.topikvideo.app.torrent.TorrentEngineState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Разделы экрана настроек. */
enum class SettingsTab { GENERAL, PLAYER, NETWORK, ABOUT }

/** Сообщение о результате действия (без кнопки «Сохранить»). */
sealed interface SettingsMessage {
    data class Info(val text: String) : SettingsMessage
    data class Error(val text: String) : SettingsMessage
}

data class SettingsUiState(
    val tab: SettingsTab = SettingsTab.GENERAL,
    val tmdbApiKey: String = AppSettings.DEFAULT_TMDB_API_KEY,
    val tmdbApiUrl: String = "",
    val tmdbImageUrl: String = "",
    val torznabUrl: String = "",
    val torznabApiKey: String = "",
    val preferredPlayer: PlayerType = PlayerType.EXOPLAYER,
    val torrentEngine: TorrentEngineType = TorrentEngineType.EXTERNAL,
    val torrentSearchMode: TorrentSearchMode = TorrentSearchMode.BUILTIN,
    val torrServerUrl: String = AppSettings.DEFAULT_TORRSERVER_URL,
    val builtinEnginePort: String = AppSettings.DEFAULT_BUILTIN_PORT,
    val interfaceMode: InterfaceMode = InterfaceMode.PERFORMANCE,
    val uiScalePercent: Int = AppSettings.DEFAULT_UI_SCALE,
    val uiLanguage: AppLanguage = AppLanguage.DEFAULT,
    val audioLanguage: String = Languages.AUTO,
    val regionCountry: String = "",
    val autoplayNextEpisode: Boolean = true,
    val vimuApkUrl: String = "",
    /** Подключённые внешние JS-парсеры онлайн-источников. */
    val jsParsers: List<JsParserConfig> = emptyList(),
    val jsParserUrl: String = "",
    val isCheckingServer: Boolean = false,
    val loaded: Boolean = false,
    val message: SettingsMessage? = null,
    val trackersCount: Int = 0,
    val engineStatus: EngineStatus = EngineStatus.STOPPED,
    /** Проверка обновлений / загрузка APK. */
    val checkingUpdate: Boolean = false,
    val updateMessage: String? = null,
    val updateFailed: Boolean = false,
    /** Откат к предыдущей версии. */
    val rollbackChecking: Boolean = false,
    val rollbackVisible: Boolean = false,
    val rollbackVersion: String? = null,
    val rollbackApkUrl: String? = null,
    val rollingBack: Boolean = false,
    val aboutVisible: Boolean = false,
    val supportVisible: Boolean = false,
    /** Диалог «Написать разработчику». */
    val feedbackVisible: Boolean = false,
    val feedbackSending: Boolean = false,
    val feedbackMessage: String? = null,
    /** Установленные на устройстве внешние плееры. */
    val installedPlayers: List<PlayerType> = emptyList(),
    /** Статус установки компонентов: true — установлен. */
    val componentStatus: Map<InstallableComponent, Boolean> = emptyMap(),
    val installingComponent: InstallableComponent? = null,
    val installProgress: Int = 0,
    val installMessage: String? = null,
    val sendingReport: Boolean = false,
    val reportMessage: String? = null,
    /** Визуальный стиль кнопок интерфейса. */
    val buttonStyle: ButtonStyle = ButtonStyle.MODERN,
    /** Идёт поиск и загрузка последней стабильной версии. */
    val installingStable: Boolean = false,
) {
    /** Варианты языка звуковых дорожек для текущего региона. */
    val audioOptions: List<com.topikvideo.app.data.settings.AudioLanguageOption>
        get() = Languages.audioOptions(regionCountry)
}

/** ViewModel экрана настроек: загрузка из DataStore и мгновенное сохранение. */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    trackersRepository: TrackersRepository,
    engineState: StateFlow<TorrentEngineState>,
    private val externalTorrServerClient: ExternalTorrServerClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = runCatching { settingsRepository.settings.first() }.getOrElse { error ->
                _uiState.update {
                    it.copy(message = SettingsMessage.Error(error.message ?: "Не удалось загрузить настройки"))
                }
                return@launch
            }
            _uiState.update { state ->
                state.copy(
                    tmdbApiKey = settings.tmdbApiKey,
                    tmdbApiUrl = settings.tmdbApiUrl,
                    tmdbImageUrl = settings.tmdbImageUrl,
                    torznabUrl = settings.torznabUrl,
                    torznabApiKey = settings.torznabApiKey,
                    preferredPlayer = settings.preferredPlayer,
                    torrentEngine = settings.torrentEngine,
                    torrentSearchMode = settings.torrentSearchMode,
                    torrServerUrl = settings.torrServerUrl,
                    builtinEnginePort = settings.builtinEnginePort,
                    interfaceMode = settings.interfaceMode,
                    uiScalePercent = settings.uiScalePercent,
                    uiLanguage = settings.uiLanguage,
                    audioLanguage = settings.audioLanguage,
                    regionCountry = settings.regionCountry,
                    autoplayNextEpisode = settings.autoplayNextEpisode,
                    vimuApkUrl = settings.vimuApkUrl,
                    jsParsers = settings.jsParsers,
                    buttonStyle = settings.buttonStyle,
                    loaded = true,
                )
            }
            refreshComponentStatus()
            if (settings.torrentEngine == TorrentEngineType.EXTERNAL) checkTorrServer()
        }
        viewModelScope.launch {
            trackersRepository.trackers.collect { list ->
                _uiState.update { it.copy(trackersCount = list.size) }
            }
        }
        viewModelScope.launch {
            engineState.collect { engine ->
                _uiState.update { it.copy(engineStatus = engine.status) }
            }
        }
    }

    fun selectTab(tab: SettingsTab) = _uiState.update { it.copy(tab = tab) }

    // --- Мгновенное сохранение текстовых полей ---

    fun onTmdbApiKeyChange(value: String) {
        val clean = AppSettings.sanitizeTmdbApiKey(value).take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(tmdbApiKey = clean, message = null) }
        persist { settingsRepository.updateTmdbApiKey(clean) }
    }

    fun onTmdbApiUrlChange(value: String) {
        val clean = value.take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(tmdbApiUrl = clean, message = null) }
        persist { settingsRepository.updateTmdbApiUrl(clean) }
    }

    fun onTmdbImageUrlChange(value: String) {
        val clean = value.take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(tmdbImageUrl = clean, message = null) }
        persist { settingsRepository.updateTmdbImageUrl(clean) }
    }

    fun onTorznabUrlChange(value: String) {
        val clean = value.take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(torznabUrl = clean, message = null) }
        persist { settingsRepository.updateTorznabUrl(clean) }
    }

    fun onTorznabApiKeyChange(value: String) {
        val clean = value.take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(torznabApiKey = clean, message = null) }
        persist { settingsRepository.updateTorznabApiKey(clean) }
    }

    fun onTorrServerUrlChange(value: String) {
        val clean = value.take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(torrServerUrl = clean, message = null) }
        persist { settingsRepository.updateTorrServerUrl(clean) }
    }

    /** Порт/параметры встроенного торрент-движка (сохраняется мгновенно). */
    fun onBuiltinEnginePortChange(value: String) {
        val clean = value.take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(builtinEnginePort = clean, message = null) }
        persist { settingsRepository.setBuiltinEnginePort(clean) }
    }

    fun onVimuApkUrlChange(value: String) {
        val clean = value.take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(vimuApkUrl = clean, message = null) }
        persist { settingsRepository.setVimuApkUrl(clean) }
    }

    // --- Внешние JS-парсеры онлайн-источников ---

    fun onJsParserUrlChange(value: String) {
        _uiState.update { it.copy(jsParserUrl = value.take(MAX_FIELD_LENGTH), message = null) }
    }

    /** Добавляет JS-плагин по введённому URL (имя — домен). */
    fun addJsParser() {
        val url = _uiState.value.jsParserUrl.trim()
        if (!isHttpUrl(url)) {
            _uiState.update { it.copy(message = SettingsMessage.Error("URL JS-парсера должен начинаться с http:// или https://")) }
            return
        }
        val current = _uiState.value.jsParsers
        if (current.any { it.url == url }) {
            _uiState.update { it.copy(message = SettingsMessage.Error("Этот JS-парсер уже добавлен")) }
            return
        }
        val name = runCatching { java.net.URI(url).host }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "JS-парсер"
        val updated = current + JsParserConfig(id = url, name = name, url = url, enabled = true)
        _uiState.update { it.copy(jsParsers = updated, jsParserUrl = "", message = null) }
        persist { settingsRepository.updateJsParsers(updated) }
    }

    /** Включает/выключает плагин без удаления. */
    fun toggleJsParser(id: String) {
        val updated = _uiState.value.jsParsers.map { parser ->
            if (parser.id == id) parser.copy(enabled = !parser.enabled) else parser
        }
        _uiState.update { it.copy(jsParsers = updated, message = null) }
        persist { settingsRepository.updateJsParsers(updated) }
    }

    /** Удаляет плагин из списка. */
    fun removeJsParser(id: String) {
        val updated = _uiState.value.jsParsers.filterNot { it.id == id }
        _uiState.update { it.copy(jsParsers = updated, message = null) }
        persist { settingsRepository.updateJsParsers(updated) }
    }

    private fun persist(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure { error ->
                _uiState.update {
                    it.copy(message = SettingsMessage.Error(error.message ?: "Не удалось сохранить настройку"))
                }
            }
        }
    }

    /** Язык интерфейса применяется мгновенно (локаль UI и язык запросов TMDB). */
    fun selectUiLanguage(language: AppLanguage) {
        _uiState.update { it.copy(uiLanguage = language, message = null) }
        persist { settingsRepository.setUiLanguage(language) }
    }

    /** Язык звуковых дорожек по умолчанию. */
    fun selectAudioLanguage(key: String) {
        _uiState.update { it.copy(audioLanguage = key, message = null) }
        persist { settingsRepository.setAudioLanguage(key) }
    }

    /** Автозапуск следующей серии. */
    fun setAutoplayNext(enabled: Boolean) {
        _uiState.update { it.copy(autoplayNextEpisode = enabled, message = null) }
        persist { settingsRepository.setAutoplayNextEpisode(enabled) }
    }

    /** Пересчитывает установленные плееры и статус компонентов. */
    fun refreshComponentStatus() {
        val context = AppGraph.appContext
        val installed = PlayerCatalog.externalPlayers
            .filter { it.installedPackage(context) != null }
            .map { it.type }
        val status = InstallableComponent.entries.associateWith { ComponentInstaller.isInstalled(context, it) }
        _uiState.update { it.copy(installedPlayers = installed, componentStatus = status) }
    }

    /** Устанавливает компонент: скачивание с прогрессом и запуск системного установщика. */
    fun installComponent(component: InstallableComponent) {
        if (_uiState.value.installingComponent != null) return
        _uiState.update { it.copy(installingComponent = component, installProgress = 0, installMessage = null) }
        viewModelScope.launch {
            try {
                val started = ComponentInstaller.install(
                    context = AppGraph.appContext,
                    client = NetworkModule.okHttpClient,
                    component = component,
                    vimuApkUrl = _uiState.value.vimuApkUrl,
                    onProgress = { percent -> _uiState.update { it.copy(installProgress = percent) } },
                )
                _uiState.update {
                    it.copy(
                        installingComponent = null,
                        installProgress = 0,
                        installMessage = if (started) {
                            "Подтвердите установку ${component.title}"
                        } else {
                            "Разрешите установку из неизвестных источников и повторите"
                        },
                    )
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        installingComponent = null,
                        installProgress = 0,
                        installMessage = "Не удалось установить ${component.title}: ${error.message}",
                    )
                }
            } finally {
                refreshComponentStatus()
            }
        }
    }

    /** Отправка отчёта разработчику (накопительный лог ошибок + данные устройства). */
    fun sendReport() {
        if (_uiState.value.sendingReport) return
        // Отправляем только при наличии реальных ошибок: пустой лог — отчёт не нужен.
        val hasErrors = !ErrorLogManager.read().isNullOrBlank() || NetworkErrorLog.snapshot().isNotEmpty()
        if (!hasErrors) {
            _uiState.update { it.copy(reportMessage = "Ошибок не обнаружено — отчёт не требуется") }
            return
        }
        _uiState.update { it.copy(sendingReport = true, reportMessage = "Отправка…") }
        viewModelScope.launch {
            val settings = runCatching { settingsRepository.settings.first() }.getOrNull() ?: AppSettings()
            val result = ErrorReporter.send(AppGraph.appContext, NetworkModule.okHttpClient, settings)
            _uiState.update {
                it.copy(
                    sendingReport = false,
                    reportMessage = if (result.isSuccess) {
                        "Отчёт успешно отправлен"
                    } else {
                        "Не удалось отправить отчёт: ${result.exceptionOrNull()?.message}"
                    },
                )
            }
        }
    }

    /** Выбор плеера применяется сразу. */
    fun selectPlayer(player: PlayerType) {
        _uiState.update { it.copy(preferredPlayer = player, message = null) }
        persist { settingsRepository.setPreferredPlayer(player) }
    }

    /** Выбор торрент-движка применяется сразу; для внешнего режима проверяем TorrServer. */
    fun selectEngine(engine: TorrentEngineType) {
        _uiState.update { it.copy(torrentEngine = engine, message = null) }
        persist { settingsRepository.setTorrentEngine(engine) }
        if (engine == TorrentEngineType.EXTERNAL) checkTorrServer()
    }

    /** Режим интерфейса применяется сразу. */
    fun selectInterfaceMode(mode: InterfaceMode) {
        _uiState.update { it.copy(interfaceMode = mode, message = null) }
        persist { settingsRepository.setInterfaceMode(mode) }
    }

    /** Масштаб интерфейса применяется сразу. */
    fun selectUiScale(percent: Int) {
        val value = AppSettings.sanitizeUiScale(percent)
        _uiState.update { it.copy(uiScalePercent = value, message = null) }
        persist { settingsRepository.setUiScale(value) }
    }

    /** Стиль кнопок применяется мгновенно. */
    fun selectButtonStyle(style: ButtonStyle) {
        _uiState.update { it.copy(buttonStyle = style, message = null) }
        persist { settingsRepository.setButtonStyle(style) }
    }

    /** Выбор режима поиска раздач применяется сразу. */
    fun selectSearchMode(mode: TorrentSearchMode) {
        _uiState.update { it.copy(torrentSearchMode = mode, message = null) }
        persist { settingsRepository.setTorrentSearchMode(mode) }
    }

    /** Проверка доступности TorrServer (GET /echo) по адресу, введённому сейчас в поле. */
    fun checkTorrServer() {
        if (_uiState.value.isCheckingServer) return
        val url = _uiState.value.torrServerUrl.trim()
        if (!isHttpUrl(url)) {
            _uiState.update {
                it.copy(message = SettingsMessage.Error("Адрес TorrServer должен начинаться с http:// или https://"))
            }
            return
        }
        _uiState.update { it.copy(isCheckingServer = true, message = null) }
        viewModelScope.launch {
            externalTorrServerClient.echo(url)
                .onSuccess {
                    _uiState.update {
                        it.copy(isCheckingServer = false, message = SettingsMessage.Info("TorrServer доступен: $url"))
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isCheckingServer = false,
                            message = SettingsMessage.Error(
                                error.message ?: "TorrServer не запущен по адресу $url",
                            ),
                        )
                    }
                }
        }
    }

    /** Проверка свежего релиза; при наличии новой версии скачивает APK и открывает установщик. */
    fun checkForUpdate() {
        if (_uiState.value.checkingUpdate) return
        _uiState.update { it.copy(checkingUpdate = true, updateMessage = null, updateFailed = false) }
        viewModelScope.launch {
            try {
                when (val status = UpdateChecker.check(NetworkModule.okHttpClient)) {
                    UpdateStatus.NotConfigured ->
                        setUpdateMessage("Репозиторий обновлений не настроен", failed = true)
                    is UpdateStatus.UpToDate ->
                        setUpdateMessage("Установлена последняя версия (${status.current})", failed = false)
                    is UpdateStatus.Available -> {
                        val apkUrl = status.apkUrl
                        if (apkUrl.isNullOrBlank()) {
                            setUpdateMessage("Найдена версия ${status.version}, но в релизе нет APK", failed = true)
                        } else {
                            setUpdateMessage("Найдена версия ${status.version}. Загрузка…", failed = false)
                            val apk = ApkInstaller.download(NetworkModule.okHttpClient, AppGraph.appContext, apkUrl)
                            val started = ApkInstaller.install(AppGraph.appContext, apk)
                            setUpdateMessage(
                                if (started) {
                                    "Версия ${status.version} загружена — подтвердите установку"
                                } else {
                                    "Разрешите установку из неизвестных источников и повторите"
                                },
                                failed = false,
                            )
                        }
                    }
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                setUpdateMessage(error.message ?: "Не удалось проверить обновления", failed = true)
            } finally {
                _uiState.update { it.copy(checkingUpdate = false) }
            }
        }
    }

    /** Ищет последнюю стабильную версию, скачивает её APK через /gh-dl/ и запускает установку. */
    fun installStableRelease() {
        if (_uiState.value.installingStable) return
        _uiState.update { it.copy(installingStable = true, updateMessage = null, updateFailed = false) }
        viewModelScope.launch {
            try {
                val release = StableReleaseFinder.find(NetworkModule.okHttpClient)
                when {
                    release == null ->
                        setUpdateMessage("Стабильные версии не найдены", failed = true)
                    release.apkUrl.isNullOrBlank() ->
                        setUpdateMessage("В релизе ${release.version} нет APK", failed = true)
                    else -> {
                        setUpdateMessage("Загрузка стабильной версии ${release.version}…", failed = false)
                        val apk = ApkInstaller.download(
                            NetworkModule.okHttpClient,
                            AppGraph.appContext,
                            release.apkUrl,
                        )
                        val started = ApkInstaller.install(AppGraph.appContext, apk)
                        setUpdateMessage(
                            if (started) {
                                "Стабильная версия ${release.version} загружена — подтвердите установку"
                            } else {
                                "Разрешите установку из неизвестных источников и повторите"
                            },
                            failed = false,
                        )
                    }
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                setUpdateMessage(error.message ?: "Не удалось получить стабильную версию", failed = true)
            } finally {
                _uiState.update { it.copy(installingStable = false) }
            }
        }
    }

    /** Ищет предыдущий релиз и открывает диалог подтверждения отката. */
    fun requestRollback() {
        if (_uiState.value.rollbackChecking || _uiState.value.rollingBack) return
        _uiState.update { it.copy(rollbackChecking = true, updateMessage = null, updateFailed = false) }
        viewModelScope.launch {
            try {
                val release = UpdateChecker.previousRelease(
                    NetworkModule.okHttpClient,
                    com.topikvideo.app.BuildConfig.VERSION_NAME,
                )
                if (release == null) {
                    setUpdateMessage("Предыдущие версии не найдены", failed = true)
                } else {
                    _uiState.update {
                        it.copy(
                            rollbackVisible = true,
                            rollbackVersion = release.version,
                            rollbackApkUrl = release.apkUrl,
                        )
                    }
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                setUpdateMessage(error.message ?: "Не удалось получить список релизов", failed = true)
            } finally {
                _uiState.update { it.copy(rollbackChecking = false) }
            }
        }
    }

    /** Закрывает диалог отката без установки. */
    fun cancelRollback() {
        _uiState.update { it.copy(rollbackVisible = false, rollbackVersion = null, rollbackApkUrl = null) }
    }

    /** Скачивает APK выбранного релиза через прокси-воркер и запускает установку. */
    fun confirmRollback() {
        val state = _uiState.value
        if (state.rollingBack) return
        val version = state.rollbackVersion ?: return
        val apkUrl = state.rollbackApkUrl
        _uiState.update { it.copy(rollbackVisible = false, rollingBack = true) }
        if (apkUrl.isNullOrBlank()) {
            setUpdateMessage("В релизе $version нет APK", failed = true)
            _uiState.update { it.copy(rollingBack = false) }
            return
        }
        viewModelScope.launch {
            try {
                setUpdateMessage("Загрузка версии $version…", failed = false)
                val apk = ApkInstaller.download(NetworkModule.okHttpClient, AppGraph.appContext, apkUrl)
                val started = ApkInstaller.install(AppGraph.appContext, apk)
                setUpdateMessage(
                    if (started) {
                        "Версия $version загружена — подтвердите установку"
                    } else {
                        "Разрешите установку из неизвестных источников и повторите"
                    },
                    failed = false,
                )
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                setUpdateMessage(error.message ?: "Не удалось загрузить версию $version", failed = true)
            } finally {
                _uiState.update { it.copy(rollingBack = false, rollbackVersion = null, rollbackApkUrl = null) }
            }
        }
    }

    fun openAbout() = _uiState.update { it.copy(aboutVisible = true) }

    fun closeAbout() = _uiState.update { it.copy(aboutVisible = false) }

    fun openSupport() = _uiState.update { it.copy(supportVisible = true) }

    fun closeSupport() = _uiState.update { it.copy(supportVisible = false) }

    /** Открывает диалог «Написать разработчику». */
    fun openFeedback() = _uiState.update { it.copy(feedbackVisible = true, feedbackMessage = null) }

    fun closeFeedback() = _uiState.update {
        it.copy(feedbackVisible = false, feedbackSending = false, feedbackMessage = null)
    }

    /** Скрытая фоновая отправка сообщения разработчику через прокси-воркер. */
    fun sendFeedback(text: String) {
        if (_uiState.value.feedbackSending || text.isBlank()) return
        _uiState.update { it.copy(feedbackSending = true, feedbackMessage = null) }
        viewModelScope.launch {
            val ok = FeedbackReporter.send(NetworkModule.okHttpClient, text)
            _uiState.update {
                it.copy(
                    feedbackSending = false,
                    feedbackMessage = if (ok) {
                        "Сообщение отправлено разработчику"
                    } else {
                        "Не удалось отправить сообщение. Проверьте соединение и повторите"
                    },
                )
            }
        }
    }

    private fun setUpdateMessage(text: String, failed: Boolean) {
        _uiState.update { it.copy(updateMessage = text, updateFailed = failed) }
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("http://", true) || value.startsWith("https://", true)

    companion object {
        private const val MAX_FIELD_LENGTH = 512

        fun factory(
            settingsRepository: SettingsRepository,
            trackersRepository: TrackersRepository,
            engineState: StateFlow<TorrentEngineState>,
            externalTorrServerClient: ExternalTorrServerClient,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository,
                    trackersRepository,
                    engineState,
                    externalTorrServerClient,
                )
            }
        }
    }
}
