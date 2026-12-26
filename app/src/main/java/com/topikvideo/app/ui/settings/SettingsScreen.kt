package com.topikvideo.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.settings.AppLanguage
import com.topikvideo.app.data.settings.LocalAppStrings
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.data.settings.TorrentSearchMode
import com.topikvideo.app.data.update.InstallableComponent
import com.topikvideo.app.ui.components.ExpandingList
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.theme.TopikColors

/** Подсказка для пустых полей серверов: пустое значение — стандартный прокси-воркер. */
private const val EMPTY_SERVER_HINT = "Пусто = стандартный сервер"

/** Плееры, доступные для выбора по умолчанию (без Kodi). */
private val SELECTABLE_PLAYERS = listOf(
    PlayerType.ASK,
    PlayerType.VIMU,
    PlayerType.JUST_PLAYER,
    PlayerType.EXOPLAYER,
)

/** Экран настроек TopikVideo: 3 вкладки, D-Pad, мгновенное сохранение. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val topFocus = remember { FocusRequester() }

    // «Назад» с вкладок «Проигрыватель»/«Сетевые настройки» возвращает на «Основные».
    BackHandler {
        if (state.tab != SettingsTab.GENERAL) {
            viewModel.selectTab(SettingsTab.GENERAL)
        } else {
            onBack()
        }
    }

    LaunchedEffect(state.tab) {
        if (state.tab == SettingsTab.GENERAL) runCatching { topFocus.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TopikColors.Background)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 48.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                SettingsHeader(
                    engineStatus = state.engineStatus,
                    trackersCount = state.trackersCount,
                    external = state.torrentEngine == TorrentEngineType.EXTERNAL,
                )
                Spacer(Modifier.height(10.dp))
                SettingsTabs(selected = state.tab, onSelect = viewModel::selectTab)
                Spacer(Modifier.height(12.dp))

                when (state.tab) {
                    SettingsTab.GENERAL -> GeneralTab(state, viewModel, strings, topFocus)
                    SettingsTab.PLAYER -> PlayerTab(state, viewModel, strings)
                    SettingsTab.NETWORK -> NetworkTab(state, viewModel, strings)
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (state.aboutVisible) AboutDialog(onDismiss = viewModel::closeAbout)
    if (state.supportVisible) SupportDialog(onDismiss = viewModel::closeSupport)
    state.rollbackVersion?.takeIf { state.rollbackVisible }?.let { version ->
        RollbackDialog(
            version = version,
            onConfirm = viewModel::confirmRollback,
            onDismiss = viewModel::cancelRollback,
        )
    }
}

@Composable
private fun SettingsTabs(selected: SettingsTab, onSelect: (SettingsTab) -> Unit) {
    val strings = LocalAppStrings.current
    val tabs = listOf(
        SettingsTab.GENERAL to strings.tabGeneral,
        SettingsTab.PLAYER to strings.tabPlayer,
        SettingsTab.NETWORK to strings.tabNetwork,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        tabs.forEach { (tab, label) ->
            TvChip(
                text = label,
                selected = selected == tab,
                onClick = { onSelect(tab) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GeneralTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    strings: com.topikvideo.app.data.settings.AppStrings,
    topFocus: FocusRequester,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1–2) Обновление и отчёт — первыми строками.
        SettingsSection(title = strings.checkUpdates, subtitle = "Проверка новой версии приложения.") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton(
                    text = if (state.checkingUpdate) "Проверка…" else strings.checkUpdates,
                    enabled = !state.checkingUpdate,
                    onClick = viewModel::checkForUpdate,
                    modifier = Modifier.fillMaxWidth().focusRequester(topFocus),
                    primary = true,
                )
                // Компактный откат к предыдущему релизу — сразу под проверкой обновлений.
                Row {
                    TvButton(
                        text = if (state.rollbackChecking) "Поиск версии…" else "Откатить к предыдущей версии",
                        enabled = !state.rollbackChecking && !state.rollingBack,
                        onClick = viewModel::requestRollback,
                        modifier = Modifier.widthIn(max = 380.dp),
                    )
                }
                TvButton(
                    text = if (state.sendingReport) "Отправка…" else strings.sendReport,
                    enabled = !state.sendingReport,
                    onClick = viewModel::sendReport,
                    modifier = Modifier.fillMaxWidth(),
                )
                state.updateMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (state.updateFailed) TopikColors.Error else TopikColors.Success,
                    )
                }
                state.reportMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (message.startsWith("Отчёт")) TopikColors.Success else TopikColors.Error,
                    )
                }
            }
        }

        // 3) Язык интерфейса.
        InterfaceLanguageSection(state.uiLanguage, viewModel::selectUiLanguage)

        // 4–5) Режим и масштаб интерфейса.
        InterfaceModeSection(state.interfaceMode, viewModel::selectInterfaceMode)
        ScaleSection(state.uiScalePercent, viewModel::selectUiScale)

        // 6) О программе и поддержка.
        SettingsSection(
            title = strings.about,
            subtitle = "Версия ${com.topikvideo.app.BuildConfig.VERSION_NAME} • ${com.topikvideo.app.BuildConfig.BUILD_DATE}",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton(
                    text = strings.about,
                    onClick = viewModel::openAbout,
                    modifier = Modifier.fillMaxWidth(),
                )
                TvButton(
                    text = strings.support,
                    onClick = viewModel::openSupport,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }
}

@Composable
private fun InterfaceLanguageSection(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    val strings = LocalAppStrings.current
    SettingsSection(
        title = strings.interfaceLanguage,
        subtitle = "Сразу применяется к меню, кнопкам и вкладкам, а также к языку запросов TMDB.",
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppLanguage.entries.forEach { language ->
                TvChip(
                    text = language.label,
                    selected = selected == language,
                    onClick = { onSelect(language) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PlayerTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    strings: com.topikvideo.app.data.settings.AppStrings,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSection(
            title = strings.defaultPlayer,
            subtitle = "Текущий: ${PlayerCatalog.displayName(state.preferredPlayer)}.",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SELECTABLE_PLAYERS.forEach { type ->
                    PlayerOptionCard(
                        title = PlayerCatalog.displayName(type),
                        description = when (type) {
                            PlayerType.ASK -> "Показывать диалог выбора при каждом запуске видео"
                            PlayerType.EXOPLAYER -> "Встроенный Media3 ExoPlayer"
                            PlayerType.VIMU -> "Внешний плеер с поддержкой тайм-кода"
                            else -> "Внешний плеер Just (Video) Player"
                        },
                        selected = state.preferredPlayer == type,
                        onClick = { viewModel.selectPlayer(type) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Язык звуковых дорожек по умолчанию (регион BY — только ru/be).
        SettingsSection(
            title = strings.audioLanguage,
            subtitle = if (state.regionCountry == "BY") {
                "Регион Беларусь: доступны «Русский» и «Беларуская»."
            } else {
                "Формат, выбранный здесь, применяется к автовыбору раздачи и аудиодорожки."
            },
        ) {
            val options = state.audioOptions
            ExpandingList(
                title = "Язык по умолчанию",
                options = options,
                selected = options.firstOrNull { it.key == state.audioLanguage } ?: options.first(),
                label = { it.label },
                onSelect = { viewModel.selectAudioLanguage(it.key) },
            )
        }

        // Автозапуск следующей серии.
        SettingsSection(title = strings.autoplayNext, subtitle = "После окончания серии предложит следующую с отсчётом.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvChip(
                    text = strings.on,
                    selected = state.autoplayNextEpisode,
                    onClick = { viewModel.setAutoplayNext(true) },
                    modifier = Modifier.weight(1f),
                )
                TvChip(
                    text = strings.off,
                    selected = !state.autoplayNextEpisode,
                    onClick = { viewModel.setAutoplayNext(false) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        SettingsSection(
            title = strings.components,
            subtitle = "Скачайте и установите TorrServer и плееры прямо отсюда.",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InstallableComponent.entries.forEach { component ->
                    ComponentRow(
                        component = component,
                        installed = state.componentStatus[component] == true,
                        busy = state.installingComponent == component,
                        progress = state.installProgress,
                        onClick = { viewModel.installComponent(component) },
                    )
                }
                Spacer(Modifier.height(2.dp))
                SettingsLockableField(
                    value = state.vimuApkUrl,
                    onValueChange = viewModel::onVimuApkUrlChange,
                    label = "Ссылка на APK Vimu (необязательно)",
                    placeholder = "Пусто — открыть Play Store",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                )
                state.installMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TopikColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NetworkTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    strings: com.topikvideo.app.data.settings.AppStrings,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EngineSection(state, viewModel)

        SettingsSection(
            title = strings.servers,
            subtitle = "Пусто — стандартный сервер. Активируйте редактирование правой галочкой.",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsLockableField(
                    value = state.tmdbApiUrl,
                    onValueChange = viewModel::onTmdbApiUrlChange,
                    label = "Сервер TMDB API",
                    placeholder = EMPTY_SERVER_HINT,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                )
                SettingsLockableField(
                    value = state.tmdbImageUrl,
                    onValueChange = viewModel::onTmdbImageUrlChange,
                    label = "Сервер картинок TMDB",
                    placeholder = EMPTY_SERVER_HINT,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                )
                SettingsLockableField(
                    value = state.torznabUrl,
                    onValueChange = viewModel::onTorznabUrlChange,
                    label = "Torznab URL",
                    placeholder = "https://индексатор.tld/api",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                )
                SettingsLockableField(
                    value = state.torznabApiKey,
                    onValueChange = viewModel::onTorznabApiKeyChange,
                    label = "Torznab API Key",
                    placeholder = "Ключ доступа к индексатору",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                )
            }
        }

        SettingsSection(
            title = "Поиск раздач",
            subtitle = "Автономный поиск работает без внешнего сервера.",
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlayerOptionCard(
                    title = "Автономный поиск",
                    description = "Встроенный поиск по публичным агрегаторам.",
                    selected = state.torrentSearchMode == TorrentSearchMode.BUILTIN,
                    onClick = { viewModel.selectSearchMode(TorrentSearchMode.BUILTIN) },
                    modifier = Modifier.weight(1f),
                )
                PlayerOptionCard(
                    title = "Свой сервер Torznab",
                    description = "Jackett/Prowlarr по вашему адресу и API-ключу.",
                    selected = state.torrentSearchMode == TorrentSearchMode.TORZNAB,
                    onClick = { viewModel.selectSearchMode(TorrentSearchMode.TORZNAB) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
