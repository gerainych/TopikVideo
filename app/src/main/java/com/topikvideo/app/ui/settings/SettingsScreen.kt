package com.topikvideo.app.ui.settings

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.data.settings.TorrentSearchMode
import com.topikvideo.app.data.update.InstallableComponent
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** Подсказка для пустых полей серверов: пустое значение — стандартный прокси-воркер. */
private const val EMPTY_SERVER_HINT = "Пусто = стандартный сервер"

/** Экран настроек TopikVideo (адаптирован под D-Pad Android TV и сенсорный ввод). */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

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
                .padding(horizontal = 56.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                SettingsHeader(
                    engineStatus = state.engineStatus,
                    trackersCount = state.trackersCount,
                    external = state.torrentEngine == TorrentEngineType.EXTERNAL,
                )
                Spacer(Modifier.height(28.dp))

                // В самом верху — обновление и отчёт, отдельными полноширинными строками.
                SettingsSection(
                    title = "Обновления и отчёт",
                    subtitle = "Проверка новой версии и отправка отчёта разработчику.",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvButton(
                            text = if (state.checkingUpdate) "Проверка…" else "Проверить обновления",
                            enabled = !state.checkingUpdate,
                            onClick = viewModel::checkForUpdate,
                            modifier = Modifier.fillMaxWidth(),
                            primary = true,
                        )
                        TvButton(
                            text = if (state.sendingReport) "Отправка…" else "Отправить отчёт разработчику",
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

                Spacer(Modifier.height(20.dp))

                // В самом верху — два главных переключателя.
                InterfaceModeSection(state.interfaceMode, viewModel::selectInterfaceMode)
                Spacer(Modifier.height(20.dp))
                ScaleSection(state.uiScalePercent, viewModel::selectUiScale)
                Spacer(Modifier.height(20.dp))
                EngineSection(state, viewModel)

                Spacer(Modifier.height(20.dp))

                SettingsSection(
                    title = "Каталог и постеры · TMDB",
                    subtitle = "Запросы идут через прокси-воркер Cloudflare, который сам " +
                        "подставляет авторизацию (Bearer) — API-ключ вводить не нужно. " +
                        "Оставьте поля пустыми для стандартного сервера или укажите свой " +
                        "прокси-домен: пути /3/ для API и /t/p/ для картинок добавляются автоматически.",
                ) {
                    SettingsLockableField(
                        value = state.tmdbApiUrl,
                        onValueChange = viewModel::onTmdbApiUrlChange,
                        label = "Сервер TMDB API",
                        placeholder = EMPTY_SERVER_HINT,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    Spacer(Modifier.height(14.dp))
                    SettingsLockableField(
                        value = state.tmdbImageUrl,
                        onValueChange = viewModel::onTmdbImageUrlChange,
                        label = "Сервер картинок TMDB",
                        placeholder = EMPTY_SERVER_HINT,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                    )
                }

                Spacer(Modifier.height(20.dp))

                SettingsSection(
                    title = "Поиск раздач",
                    subtitle = "Автономный поиск работает без внешнего сервера. Свой сервер нужен только для Jackett/Prowlarr.",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        PlayerOptionCard(
                            title = "Автономный поиск",
                            description = "Встроенный поиск по публичным агрегаторам. Работает сразу, без настройки.",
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
                    Spacer(Modifier.height(16.dp))
                    SettingsLockableField(
                        value = state.torznabUrl,
                        onValueChange = viewModel::onTorznabUrlChange,
                        label = "Torznab URL",
                        placeholder = "https://индексатор.tld/api",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    Spacer(Modifier.height(14.dp))
                    SettingsLockableField(
                        value = state.torznabApiKey,
                        onValueChange = viewModel::onTorznabApiKeyChange,
                        label = "Torznab API Key",
                        placeholder = "Ключ доступа к индексатору",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done,
                        ),
                    )
                }

                Spacer(Modifier.height(20.dp))

                SettingsSection(
                    title = "Плеер по умолчанию",
                    subtitle = "Текущий: ${PlayerCatalog.displayName(state.preferredPlayer)}. " +
                        "Выбор применяется сразу и действует до следующего изменения.",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        (listOf(PlayerType.ASK, PlayerType.EXOPLAYER) + state.installedPlayers)
                            .distinct()
                            .forEach { type ->
                                PlayerOptionCard(
                                    title = PlayerCatalog.displayName(type),
                                    description = when (type) {
                                        PlayerType.ASK -> "Показывать диалог выбора при каждом запуске видео"
                                        PlayerType.EXOPLAYER -> "Встроенный Media3 ExoPlayer"
                                        else -> "Внешний плеер"
                                    },
                                    selected = state.preferredPlayer == type,
                                    onClick = { viewModel.selectPlayer(type) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                    }
                }

                Spacer(Modifier.height(20.dp))

                SettingsSection(
                    title = "Установка компонентов",
                    subtitle = "Скачайте и установите TorrServer и плееры прямо отсюда. " +
                        "Загрузка идёт с прогрессом, установка — через системный установщик.",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InstallableComponent.entries.forEach { component ->
                            ComponentRow(
                                component = component,
                                installed = state.componentStatus[component] == true,
                                busy = state.installingComponent == component,
                                progress = state.installProgress,
                                onClick = { viewModel.installComponent(component) },
                            )
                        }
                        Spacer(Modifier.height(4.dp))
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

                Spacer(Modifier.height(20.dp))

                SettingsSection(
                    title = "О программе",
                    subtitle = "Сведения о приложении, версии и лицензиях.",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvButton(
                            text = "Поддержать проект и автора",
                            onClick = viewModel::openSupport,
                            modifier = Modifier.fillMaxWidth(),
                            primary = true,
                        )
                        TvButton(
                            text = "О программе",
                            onClick = viewModel::openAbout,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrimaryActionButton(
                        text = if (state.isSaving) "Сохранение…" else "Сохранить настройки",
                        enabled = state.loaded && !state.isSaving,
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.save()
                        },
                    )
                    Spacer(Modifier.width(20.dp))
                    SettingsMessageText(message = state.message)
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (state.aboutVisible) {
        AboutDialog(onDismiss = viewModel::closeAbout)
    }
    if (state.supportVisible) {
        SupportDialog(onDismiss = viewModel::closeSupport)
    }
}
