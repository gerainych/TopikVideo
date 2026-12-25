package com.topikvideo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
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
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.TvChip

/** Переключатель «Торрент-движок» и адрес TorrServer. */
@Composable
fun EngineSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    SettingsSection(
        title = "Торрент-движок",
        subtitle = "TorrServer — отдельное приложение на этом устройстве или в локальной сети. " +
            "Встроенный запускается только при нажатии «Смотреть».",
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PlayerOptionCard(
                title = "TorrServer",
                description = "Рекомендуется для слабых устройств: приложение только открывает поток.",
                selected = state.torrentEngine == TorrentEngineType.EXTERNAL,
                onClick = { viewModel.selectEngine(TorrentEngineType.EXTERNAL) },
                modifier = Modifier.weight(1f),
            )
            PlayerOptionCard(
                title = "Встроенный",
                description = "Без внешних приложений, но расходует больше памяти.",
                selected = state.torrentEngine == TorrentEngineType.INTERNAL,
                onClick = { viewModel.selectEngine(TorrentEngineType.INTERNAL) },
                modifier = Modifier.weight(1f),
            )
        }
        if (state.torrentEngine == TorrentEngineType.EXTERNAL) {
            Spacer(Modifier.height(14.dp))
            SettingsLockableField(
                value = state.torrServerUrl,
                onValueChange = viewModel::onTorrServerUrlChange,
                label = "Адрес TorrServer (IP и порт)",
                placeholder = AppSettings.DEFAULT_TORRSERVER_URL,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TvButton(
                    text = if (state.isCheckingServer) "Проверка подключения…" else "Проверить подключение",
                    enabled = !state.isCheckingServer,
                    onClick = viewModel::checkTorrServer,
                )
                TvButton(
                    text = "Сохранить адрес",
                    enabled = state.loaded && !state.isSaving,
                    onClick = viewModel::save,
                )
            }
            Spacer(Modifier.height(10.dp))
            SettingsMessageText(state.message)
        }
    }
}

/** Переключатель «Режим интерфейса»; применяется сразу. */
@Composable
fun InterfaceModeSection(selected: InterfaceMode, onSelect: (InterfaceMode) -> Unit) {
    SettingsSection(
        title = "Режим интерфейса",
        subtitle = "«Производительность» подходит для приставок с 1–2 ГБ памяти.",
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PlayerOptionCard(
                title = "Производительность",
                description = "Лёгкие картинки, без анимаций и эффектов.",
                selected = selected == InterfaceMode.PERFORMANCE,
                onClick = { onSelect(InterfaceMode.PERFORMANCE) },
                modifier = Modifier.weight(1f),
            )
            PlayerOptionCard(
                title = "Качество визуала",
                description = "Крупные постеры, плавные переходы, размытый фон и анимация фокуса.",
                selected = selected == InterfaceMode.QUALITY,
                onClick = { onSelect(InterfaceMode.QUALITY) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Масштаб интерфейса; применяется мгновенно через LocalDensity. */
@Composable
fun ScaleSection(selected: Int, onSelect: (Int) -> Unit) {
    SettingsSection(
        title = "Масштаб интерфейса",
        subtitle = "Увеличьте элементы, если сидите далеко от экрана, или уменьшите, чтобы влезало больше.",
    ) {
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
