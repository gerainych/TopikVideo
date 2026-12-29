package com.topikvideo.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.topikvideo.app.BuildConfig
import com.topikvideo.app.data.AppVersion
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.data.settings.LocalAppStrings
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.data.settings.TorrentEngineType
import com.topikvideo.app.data.settings.TorrentSearchMode
import com.topikvideo.app.data.update.InstallableComponent
import com.topikvideo.app.ui.components.ExpandingList
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.theme.LocalButtonStyle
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

/** Экран настроек TopikVideo: современные вкладки или классическое двухпанельное меню. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val classic = LocalButtonStyle.current == ButtonStyle.CLASSIC

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TopikColors.Background)
            .imePadding(),
    ) {
        if (classic) {
            ClassicSettingsLayout(state, viewModel, strings, onBack)
        } else {
            ModernSettingsLayout(state, viewModel, strings, onBack)
        }
    }

    if (state.aboutVisible) {
        AboutDialog(onDismiss = viewModel::closeAbout, onWriteToDeveloper = viewModel::openFeedback)
    }
    if (state.supportVisible) SupportDialog(onDismiss = viewModel::closeSupport)
    if (state.feedbackVisible) {
        FeedbackDialog(
            sending = state.feedbackSending,
            result = state.feedbackMessage,
            onSend = viewModel::sendFeedback,
            onDismiss = viewModel::closeFeedback,
        )
    }
    state.rollbackVersion?.takeIf { state.rollbackVisible }?.let { version ->
        RollbackDialog(
            version = version,
            onConfirm = viewModel::confirmRollback,
            onDismiss = viewModel::cancelRollback,
        )
    }
}

/** Современный режим: три верхние вкладки и вертикальный список секций. */
@Composable
private fun ModernSettingsLayout(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    strings: com.topikvideo.app.data.settings.AppStrings,
    onBack: () -> Unit,
) {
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
                SettingsTab.ABOUT -> AboutTab(state, viewModel, strings)
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Классическое меню в стиле BSPlayer: дерево разделов слева и содержимое справа. */
@Composable
private fun ClassicSettingsLayout(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    strings: com.topikvideo.app.data.settings.AppStrings,
    onBack: () -> Unit,
) {
    val firstItemFocus = remember { FocusRequester() }
    var leftHasFocus by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) { runCatching { firstItemFocus.requestFocus() } }

    // «Назад» из правой панели возвращает фокус в левую колонку, повторное — выходит.
    BackHandler {
        if (leftHasFocus) {
            onBack()
        } else {
            leftHasFocus = true
            runCatching { firstItemFocus.requestFocus() }
        }
    }

    // Overscan-защита TV: поля по краям, чтобы меню не уезжало за левый край экрана.
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = LocalDensity.current.density,
            fontScale = 0.85f,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 18.dp),
        ) {
            // Левая панель: дерево разделов.
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(0.22f)
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "TopikVideo",
                    style = MaterialTheme.typography.titleLarge,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
                val items = listOf(
                    SettingsTab.GENERAL to strings.tabGeneral,
                    SettingsTab.PLAYER to strings.tabPlayer,
                    SettingsTab.NETWORK to strings.tabNetwork,
                    SettingsTab.ABOUT to strings.about,
                )
                items.forEachIndexed { index, (tab, label) ->
                    ClassicMenuItem(
                        label = label,
                        selected = state.tab == tab,
                        focusRequester = if (index == 0) firstItemFocus else null,
                        onFocus = { leftHasFocus = true },
                        onClick = { viewModel.selectTab(tab) },
                    )
                }
            }

            // Вертикальная разделительная линия.
            Box(Modifier.fillMaxHeight().width(1.dp).background(TopikColors.Outline))

            // Правая панель: плашка-заголовок и содержимое раздела.
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(0.78f)
                    .onFocusChanged { leftHasFocus = !it.hasFocus },
            ) {
                ClassicHeaderPlaque(tab = state.tab, strings = strings)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (state.tab) {
                        SettingsTab.GENERAL -> GeneralTab(state, viewModel, strings, remember { FocusRequester() })
                        SettingsTab.PLAYER -> PlayerTab(state, viewModel, strings)
                        SettingsTab.NETWORK -> NetworkTab(state, viewModel, strings)
                        SettingsTab.ABOUT -> AboutTab(state, viewModel, strings)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

/** Пункт левого дерева классического меню с акцентной плашкой активного раздела. */
@Composable
private fun ClassicMenuItem(
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(shape)
            .background(
                when {
                    selected -> TopikColors.Accent
                    focused -> TopikColors.FieldBackground
                    else -> Color.Transparent
                },
            )
            .border(1.dp, if (focused) Color.White else Color.Transparent, shape)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            color = if (selected) TopikColors.AccentOn else TopikColors.TextPrimary,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            softWrap = true,
        )
    }
}

/** Цветная плашка-заголовок раздела с версией, каналом и датой релиза. */
@Composable
private fun ClassicHeaderPlaque(
    tab: SettingsTab,
    strings: com.topikvideo.app.data.settings.AppStrings,
) {
    val title = when (tab) {
        SettingsTab.GENERAL -> strings.tabGeneral
        SettingsTab.PLAYER -> strings.tabPlayer
        SettingsTab.NETWORK -> strings.tabNetwork
        SettingsTab.ABOUT -> strings.about
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1565C0))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = AppVersion.short,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = BuildConfig.BUILD_DATE,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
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
        SettingsSection(title = strings.checkUpdates, subtitle = "Проверка новой версии и установка стабильной сборки.") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Две кнопки обновления в одну горизонтальную строку.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton(
                        text = if (state.checkingUpdate) "Проверка…" else strings.checkUpdates,
                        enabled = !state.checkingUpdate,
                        onClick = viewModel::checkForUpdate,
                        modifier = Modifier.weight(1f).focusRequester(topFocus),
                        primary = true,
                    )
                    TvButton(
                        text = if (state.installingStable) "Поиск стабильной…" else "Последняя стабильная",
                        enabled = !state.installingStable,
                        onClick = viewModel::installStableRelease,
                        modifier = Modifier.weight(1f),
                    )
                }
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

        // 3–4) Режим и масштаб интерфейса.
        InterfaceModeSection(state.interfaceMode, viewModel::selectInterfaceMode)
        ScaleSection(state.uiScalePercent, viewModel::selectUiScale)

        // Стиль кнопок: применяется мгновенно ко всем основным кнопкам.
        ButtonStyleSection(state.buttonStyle, viewModel::selectButtonStyle)

        // 5) О программе и поддержка.
        SettingsSection(
            title = strings.about,
            subtitle = AppVersion.full,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton(
                    text = strings.about,
                    onClick = viewModel::openAbout,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Прямая форма обратной связи доступна и в современном виде настроек.
                TvButton(
                    text = "Написать разработчику",
                    onClick = viewModel::openFeedback,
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
private fun ButtonStyleSection(selected: ButtonStyle, onSelect: (ButtonStyle) -> Unit) {
    SettingsSection(
        title = "Вид меню",
        subtitle = "Способ отображения меню настроек. Применяется сразу.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PlayerOptionCard(
                title = "Современный",
                description = "Три верхние вкладки и карточки-секции.",
                selected = selected == ButtonStyle.MODERN,
                onClick = { onSelect(ButtonStyle.MODERN) },
                modifier = Modifier.fillMaxWidth(),
            )
            PlayerOptionCard(
                title = "Классическое меню",
                description = "Двухпанельное меню в стиле BSPlayer с деревом разделов слева.",
                selected = selected == ButtonStyle.CLASSIC,
                onClick = { onSelect(ButtonStyle.CLASSIC) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Раздел «О программе» классического меню: версия и кнопки. */
@Composable
private fun AboutTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    strings: com.topikvideo.app.data.settings.AppStrings,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSection(title = strings.about, subtitle = AppVersion.full) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton(
                    text = strings.about,
                    onClick = viewModel::openAbout,
                    modifier = Modifier.fillMaxWidth(),
                )
                TvButton(
                    text = "Написать разработчику",
                    onClick = viewModel::openFeedback,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
                TvButton(
                    text = strings.support,
                    onClick = viewModel::openSupport,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SettingsSection(
            title = "Разработчик",
            subtitle = "Gerainych · TopikVideo",
        ) {
            Text(
                text = "Версия ${AppVersion.short}, дата сборки ${BuildConfig.BUILD_DATE}.",
                style = MaterialTheme.typography.bodyLarge,
                color = TopikColors.TextSecondary,
            )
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
        // Плашка-предупреждение о встроенном плеере — в обоих режимах меню.
        PlayerNotice()
        if (LocalButtonStyle.current == ButtonStyle.CLASSIC) {
            ClassicPlayerTab(state, viewModel, strings)
        } else {
            ModernPlayerTab(state, viewModel, strings)
        }
    }
}

/** Контрастная информационная плашка о преимуществах встроенного плеера. */
@Composable
private fun PlayerNotice() {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF14315E))
            .border(1.dp, Color(0xFF5B8DEF), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "ⓘ",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Внимание: гарантированно стабильная работа (точное сохранение тайм-кода и автопереход серий) " +
                "обеспечивается только во встроенном плеере TopikVideo. При использовании сторонних плееров " +
                "(Vimu / Just Player) возможны ограничения на уровне их API.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
        )
    }
}

@Composable
private fun ModernPlayerTab(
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

        // Язык звуковых дорожек по умолчанию (без региональных блокировок).
        SettingsSection(
            title = strings.audioLanguage,
            subtitle = "Формат, выбранный здесь, применяется к автовыбору раздачи и аудиодорожки.",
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

/** Классический режим вкладки «Проигрыватель»: компактные радиокнопки, чекбокс и одна строка установки. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassicPlayerTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    strings: com.topikvideo.app.data.settings.AppStrings,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Группа «Плеер по умолчанию»: радиокнопки ◉/○ сеткой 2x2.
        SettingsSection(
            title = strings.defaultPlayer,
            subtitle = "Текущий: ${PlayerCatalog.displayName(state.preferredPlayer)}.",
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 2,
            ) {
                SELECTABLE_PLAYERS.forEach { type ->
                    ClassicRadioOption(
                        text = PlayerCatalog.displayName(type),
                        selected = state.preferredPlayer == type,
                        onClick = { viewModel.selectPlayer(type) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Группа «Язык звуковых дорожек».
        SettingsSection(
            title = strings.audioLanguage,
            subtitle = "Формат, выбранный здесь, применяется к автовыбору раздачи и аудиодорожки.",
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

        // Группа «Параметры»: компактный чекбокс.
        SettingsSection(title = "Параметры", subtitle = "Поведение встроенного плеера.") {
            ClassicCheckOption(
                text = strings.autoplayNext,
                checked = state.autoplayNextEpisode,
                onClick = { viewModel.setAutoplayNext(!state.autoplayNextEpisode) },
            )
        }

        // Группа «Установка компонентов»: кнопки компактно в одну строку.
        SettingsSection(
            title = strings.components,
            subtitle = "Установите TorrServer и плееры одной строкой.",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InstallableComponent.entries.forEach { component ->
                        TvButton(
                            text = component.title,
                            enabled = state.installingComponent != component,
                            primary = state.componentStatus[component] != true,
                            onClick = { viewModel.installComponent(component) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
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

        // Внешние JS-парсеры онлайн-источников (.m3u8 / .mp4).
        SettingsSection(
            title = "Внешние JS-парсеры (онлайн)",
            subtitle = "Плагины ищут прямые онлайн-потоки и показываются в общем списке с бейджем [Онлайн].",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.jsParsers.isEmpty()) {
                    Text(
                        text = "Пока не подключено ни одного JS-парсера.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TopikColors.TextSecondary,
                    )
                }
                state.jsParsers.forEach { parser ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = parser.name,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                                color = TopikColors.TextPrimary,
                                softWrap = true,
                            )
                            Text(
                                text = parser.url,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = TopikColors.TextSecondary,
                                softWrap = true,
                                modifier = Modifier.heightIn(min = 36.dp),
                            )
                        }
                        TvChip(
                            text = if (parser.enabled) strings.on else strings.off,
                            selected = parser.enabled,
                            onClick = { viewModel.toggleJsParser(parser.id) },
                        )
                        TvButton(
                            text = "Удалить",
                            onClick = { viewModel.removeJsParser(parser.id) },
                        )
                    }
                }
                SettingsTextField(
                    value = state.jsParserUrl,
                    onValueChange = viewModel::onJsParserUrlChange,
                    label = "URL JS-плагина",
                    placeholder = "https://example.com/parser.js",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                )
                TvButton(
                    text = "+ Добавить JS-парсер",
                    onClick = viewModel::addJsParser,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }
}
