package com.topikvideo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.data.settings.LocalAppStrings
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.theme.LocalButtonStyle

/** Переключатель «Торрент-движок» и адрес TorrServer (сохраняется мгновенно). */
@Composable
fun EngineSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    SettingsSection(
        title = "Торрент-движок",
        subtitle = "TorrServer — отдельное приложение на этом устройстве или в локальной сети. " +
            "Встроенный запускается только при нажатии «Смотреть».",
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayerOptionCard(
                title = "TorrServer",
                description = "Рекомендуется для слабых устройств: приложение только открывает поток.",
                selected = state.torrentEngine == TorrentEngineType.EXTERNAL,
                onClick = { viewModel.selectEngine(TorrentEngineType.EXTERNAL) },
                modifier = Modifier.weight(1f),
            )
            PlayerOptionCard(
                title = "Встроенный",
                description = "(экспериментальный, рекомендуется TorrServer) Без внешних приложений, но расходует больше памяти.",
                selected = state.torrentEngine == TorrentEngineType.INTERNAL,
                onClick = { viewModel.selectEngine(TorrentEngineType.INTERNAL) },
                modifier = Modifier.weight(1f),
            )
        }
        if (state.torrentEngine == TorrentEngineType.EXTERNAL) {
            Spacer(Modifier.height(8.dp))
            SettingsLockableField(
                value = state.torrServerUrl,
                onValueChange = viewModel::onTorrServerUrlChange,
                label = "Адрес TorrServer (IP и порт)",
                placeholder = AppSettings.DEFAULT_TORRSERVER_URL,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(
                    text = if (state.isCheckingServer) "Проверка подключения…" else "Проверить подключение",
                    enabled = !state.isCheckingServer,
                    onClick = viewModel::checkTorrServer,
                )
            }
            Spacer(Modifier.height(6.dp))
            SettingsMessageText(state.message)
        } else {
            // Встроенный движок: строка ввода порта/параметров (не выглядит «пустым»).
            Spacer(Modifier.height(8.dp))
            SettingsLockableField(
                value = state.builtinEnginePort,
                onValueChange = viewModel::onBuiltinEnginePortChange,
                label = "Порт встроенного движка",
                placeholder = AppSettings.DEFAULT_BUILTIN_PORT,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(6.dp))
            SettingsMessageText(state.message)
        }
    }
}

/** Переключатель «Режим интерфейса»; применяется сразу. */
@Composable
fun InterfaceModeSection(selected: InterfaceMode, onSelect: (InterfaceMode) -> Unit) {
    val strings = LocalAppStrings.current
    SettingsSection(
        title = strings.interfaceMode,
        subtitle = "«Производительность» подходит для приставок с 1–2 ГБ памяти.",
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayerOptionCard(
                title = strings.performance,
                description = "Лёгкие картинки, без анимаций и эффектов.",
                selected = selected == InterfaceMode.PERFORMANCE,
                onClick = { onSelect(InterfaceMode.PERFORMANCE) },
                modifier = Modifier.weight(1f),
            )
            PlayerOptionCard(
                title = strings.quality,
                description = "Крупные постеры, плавные переходы, размытый фон и анимация фокуса.",
                selected = selected == InterfaceMode.QUALITY,
                onClick = { onSelect(InterfaceMode.QUALITY) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Масштаб интерфейса; применяется мгновенно через LocalDensity. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScaleSection(selected: Int, onSelect: (Int) -> Unit) {
    val strings = LocalAppStrings.current
    SettingsSection(
        title = strings.uiScale,
        subtitle = "Увеличьте элементы, если сидите далеко от экрана, или уменьшите, чтобы влезало больше.",
    ) {
        if (LocalButtonStyle.current == ButtonStyle.CLASSIC) {
            // Классическое меню: гибкий ряд радиокнопок ◉/○, переносится при крупном масштабе.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppSettings.UI_SCALE_OPTIONS.forEach { percent ->
                    ClassicScaleOption(
                        percent = percent,
                        selected = selected == percent,
                        onClick = { onSelect(percent) },
                    )
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppSettings.UI_SCALE_OPTIONS.forEach { percent ->
                    TvChip(
                        text = "$percent%",
                        selected = selected == percent,
                        onClick = { onSelect(percent) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
