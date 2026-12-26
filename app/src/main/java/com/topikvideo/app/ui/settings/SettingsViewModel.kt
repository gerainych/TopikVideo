package com.topikvideo.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.topikvideo.app.data.playback.ExternalTorrServerClient
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.report.ErrorReporter
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.data.settings.SettingsRepository
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.data.settings.TorrentSearchMode
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.data.trackers.TrackersRepository
import com.topikvideo.app.data.update.ApkInstaller
import com.topikvideo.app.data.update.ComponentInstaller
import com.topikvideo.app.data.update.InstallableComponent
import com.topikvideo.app.data.update.UpdateChecker
import com.topikvideo.app.data.update.UpdateStatus
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.di.NetworkModule
import com.topikvideo.app.torrent.EngineStatus
import com.topikvideo.app.torrent.TorrentEngineState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Сообщение под кнопкой «Сохранить». */
sealed interface SettingsMessage {
    data object Saved : SettingsMessage
    data class Info(val text: String) : SettingsMessage
    data class Error(val text: String) : SettingsMessage
}

data class SettingsUiState(
    val tmdbApiKey: String = AppSettings.DEFAULT_TMDB_API_KEY,
    val tmdbApiUrl: String = "",
    val tmdbImageUrl: String = "",
    val torznabUrl: String = "",
    val torznabApiKey: String = "",
    val preferredPlayer: PlayerType = PlayerType.EXOPLAYER,
    val torrentEngine: TorrentEngineType = TorrentEngineType.EXTERNAL,
    val torrentSearchMode: TorrentSearchMode = TorrentSearchMode.BUILTIN,
    val torrServerUrl: String = AppSettings.DEFAULT_TORRSERVER_URL,
    val interfaceMode: InterfaceMode = InterfaceMode.PERFORMANCE,
    val uiScalePercent: Int = AppSettings.DEFAULT_UI_SCALE,
    val vimuApkUrl: String = "",
    val isCheckingServer: Boolean = false,
    val loaded: Boolean = false,
    val isSaving: Boolean = false,
    val message: SettingsMessage? = null,
    val trackersCount: Int = 0,
    val engineStatus: EngineStatus = EngineStatus.STOPPED,
    /** Проверка обновлений / загрузка APK. */
    val checkingUpdate: Boolean = false,
    val updateMessage: String? = null,
    val updateFailed: Boolean = false,
    val aboutVisible: Boolean = false,
    val supportVisible: Boolean = false,
    /** Установленные на устройстве внешние плееры. */
    val installedPlayers: List<PlayerType> = emptyList(),
    /** Статус установки компонентов: true — установлен. */
    val componentStatus: Map<InstallableComponent, Boolean> = emptyMap(),
    /** Компонент, который сейчас скачивается/устанавливается. */
    val installingComponent: InstallableComponent? = null,
    val installProgress: Int = 0,
    val installMessage: String? = null,
    /** Отправка отчёта разработчику. */
    val sendingReport: Boolean = false,
    val reportMessage: String? = null,
)

/** ViewModel экрана настроек: загрузка из DataStore, валидация и сохранение. */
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
                    interfaceMode = settings.interfaceMode,
                    uiScalePercent = settings.uiScalePercent,
                    vimuApkUrl = settings.vimuApkUrl,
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

    fun onTmdbApiKeyChange(value: String) {
        val clean = AppSettings.sanitizeTmdbApiKey(value).take(MAX_FIELD_LENGTH)
        _uiState.update { it.copy(tmdbApiKey = clean, message = null) }
    }

    fun onTmdbApiUrlChange(value: String) {
        _uiState.update { it.copy(tmdbApiUrl = value.take(MAX_FIELD_LENGTH), message = null) }
    }

    fun onTmdbImageUrlChange(value: String) {
        _uiState.update { it.copy(tmdbImageUrl = value.take(MAX_FIELD_LENGTH), message = null) }
    }

    fun onTorznabUrlChange(value: String) {
        _uiState.update { it.copy(torznabUrl = value.take(MAX_FIELD_LENGTH), message = null) }
    }

    fun onTorznabApiKeyChange(value: String) {
        _uiState.update { it.copy(torznabApiKey = value.take(MAX_FIELD_LENGTH), message = null) }
    }

    fun onTorrServerUrlChange(value: String) {
        _uiState.update { it.copy(torrServerUrl = value.take(MAX_FIELD_LENGTH), message = null) }
    }

    fun onVimuApkUrlChange(value: String) {
        _uiState.update { it.copy(vimuApkUrl = value.take(MAX_FIELD_LENGTH), message = null) }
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

    /** Скрытая отправка отчёта об ошибках на эндпоинт воркера. */
    fun sendReport() {
        if (_uiState.value.sendingReport) return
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

    /** Выбор плеера применяется сразу (не требует нажатия «Сохранить»). */
    fun selectPlayer(player: PlayerType) {
        _uiState.update { it.copy(preferredPlayer = player, message = null) }
        viewModelScope.launch {
            runCatching { settingsRepository.setPreferredPlayer(player) }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = SettingsMessage.Error(error.message ?: "Не удалось сохранить выбор плеера"))
                    }
                }
        }
    }

    /** Выбор торрент-движка применяется сразу; для внешнего режима сразу проверяем TorrServer. */
    fun selectEngine(engine: TorrentEngineType) {
        _uiState.update { it.copy(torrentEngine = engine, message = null) }
        viewModelScope.launch {
            runCatching { settingsRepository.setTorrentEngine(engine) }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = SettingsMessage.Error(error.message ?: "Не удалось сохранить выбор движка"))
                    }
                }
        }
        if (engine == TorrentEngineType.EXTERNAL) checkTorrServer()
    }

    /** Режим интерфейса применяется сразу. */
    fun selectInterfaceMode(mode: InterfaceMode) {
        _uiState.update { it.copy(interfaceMode = mode, message = null) }
        viewModelScope.launch {
            runCatching { settingsRepository.setInterfaceMode(mode) }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = SettingsMessage.Error(error.message ?: "Не удалось сохранить режим интерфейса"))
                    }
                }
        }
    }

    /** Масштаб интерфейса применяется сразу (без перезапуска). */
    fun selectUiScale(percent: Int) {
        val value = AppSettings.sanitizeUiScale(percent)
        _uiState.update { it.copy(uiScalePercent = value, message = null) }
        viewModelScope.launch {
            runCatching { settingsRepository.setUiScale(value) }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = SettingsMessage.Error(error.message ?: "Не удалось сохранить масштаб интерфейса"))
                    }
                }
        }
    }

    /** Выбор режима поиска раздач применяется сразу. */
    fun selectSearchMode(mode: TorrentSearchMode) {
        _uiState.update { it.copy(torrentSearchMode = mode, message = null) }
        viewModelScope.launch {
            runCatching { settingsRepository.setTorrentSearchMode(mode) }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = SettingsMessage.Error(error.message ?: "Не удалось сохранить режим поиска"))
                    }
                }
        }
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

    /** Проверяет и сохраняет текстовые настройки одним атомарным изменением DataStore. */
    fun save() {
        val state = _uiState.value
        if (state.isSaving) return

        // Пустые значения допустимы: под капотом используется стандартный прокси-воркер.
        val tmdbApiUrl = state.tmdbApiUrl.trim()
        if (tmdbApiUrl.isNotEmpty() && !isHttpUrl(tmdbApiUrl)) {
            _uiState.update {
                it.copy(message = SettingsMessage.Error("Сервер TMDB API должен начинаться с http:// или https://"))
            }
            return
        }

        val tmdbImageUrl = state.tmdbImageUrl.trim()
        if (tmdbImageUrl.isNotEmpty() && !isHttpUrl(tmdbImageUrl)) {
            _uiState.update {
                it.copy(message = SettingsMessage.Error("Сервер картинок TMDB должен начинаться с http:// или https://"))
            }
            return
        }

        val url = state.torznabUrl.trim()
        if (url.isNotEmpty() && !isHttpUrl(url)) {
            _uiState.update {
                it.copy(message = SettingsMessage.Error("Адрес Torznab должен начинаться с http:// или https://"))
            }
            return
        }

        val torrServerUrl = state.torrServerUrl.trim()
        if (torrServerUrl.isNotEmpty() && !isHttpUrl(torrServerUrl)) {
            _uiState.update {
                it.copy(message = SettingsMessage.Error("Адрес TorrServer должен начинаться с http:// или https://"))
            }
            return
        }

        _uiState.update { it.copy(isSaving = true, message = null) }
        viewModelScope.launch {
            runCatching {
                val tmdbApiKey = AppSettings.sanitizeTmdbApiKey(state.tmdbApiKey)
                    .ifEmpty { AppSettings.DEFAULT_TMDB_API_KEY }
                settingsRepository.updateTextSettings(
                    tmdbApiKey = tmdbApiKey,
                    tmdbApiUrl = tmdbApiUrl,
                    tmdbImageUrl = tmdbImageUrl,
                    torznabUrl = url,
                    torznabApiKey = state.torznabApiKey,
                    torrServerUrl = torrServerUrl,
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        tmdbApiUrl = tmdbApiUrl,
                        tmdbImageUrl = tmdbImageUrl,
                        torznabUrl = url,
                        torrServerUrl = torrServerUrl,
                        message = SettingsMessage.Saved,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSaving = false, message = SettingsMessage.Error(error.message ?: "Не удалось сохранить настройки"))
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

    fun openAbout() = _uiState.update { it.copy(aboutVisible = true) }

    fun closeAbout() = _uiState.update { it.copy(aboutVisible = false) }

    fun openSupport() = _uiState.update { it.copy(supportVisible = true) }

    fun closeSupport() = _uiState.update { it.copy(supportVisible = false) }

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
