package com.topikvideo.app.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.ui.components.LoadingView
import com.topikvideo.app.ui.components.MessageView
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.formatSize
import com.topikvideo.app.ui.components.formatTime
import com.topikvideo.app.ui.playback.PlayRequest
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.screenPadding
import com.topikvideo.app.ui.voice.VoiceCommand
import com.topikvideo.app.ui.voice.rememberVoiceInput
import kotlinx.coroutines.launch
import android.view.KeyEvent as AndroidKeyEvent

@Composable
fun DetailsScreen(viewModel: DetailsViewModel, onPlay: (PlayRequest) -> Unit, onSettings: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val details = state.details

    if (details == null) {
        val error = state.error
        if (error == null) {
            LoadingView()
        } else {
            MessageView(error, actionLabel = "Повторить", onAction = viewModel::load)
        }
        return
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Голосовая перемотка: во время просмотра команда применяется в плеере.
    val context = androidx.compose.ui.platform.LocalContext.current
    val voice = rememberVoiceInput { spoken ->
        when (VoiceCommand.parse(spoken)) {
            is VoiceCommand.SeekTo, is VoiceCommand.SeekBy ->
                android.widget.Toast.makeText(context, "Перемотка — в плеере", android.widget.Toast.LENGTH_SHORT).show()
            null -> Unit
        }
    }
    // При открытии карточки всегда показываем постер, аннотацию и верхние кнопки.
    LaunchedEffect(Unit) { runCatching { listState.scrollToItem(0) } }
    val scrollToTop: () -> Unit = { scope.launch { runCatching { listState.animateScrollToItem(0) } } }

    Box(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val voiceKey = code == AndroidKeyEvent.KEYCODE_SEARCH ||
                    code == AndroidKeyEvent.KEYCODE_VOICE_ASSIST ||
                    code == AndroidKeyEvent.KEYCODE_ASSIST
                if (voiceKey && event.type == KeyEventType.KeyDown) {
                    voice.start()
                    true
                } else {
                    false
                }
            },
    ) {
        Backdrop(details.summary.backdropUrl, details.summary.posterUrl)
        // Единый LazyColumn: при возврате фокуса пультом вверх экран прокручивается
        // к верхним элементам, и аннотация, постер и кнопки снова полностью видны.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = screenPadding(), vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { DetailsHeader(details) }
            item { PlayButtons(state, onPlay, onFocusTop = scrollToTop) }
            item { EpisodePicker(state, { viewModel.selectSeason(it) }, viewModel::selectEpisode) }
            item {
                val error = state.releasesError
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        state.releasesLoading -> LoadingView()
                        error != null -> {
                            MessageView(error, actionLabel = "Повторить", onAction = viewModel::loadReleases)
                            TvButton("Настройки", onSettings)
                        }
                        state.catalog?.isEmpty != false -> MessageView(emptyReleasesMessage(state.releasesNotice))
                        else -> {
                            // Чистый выбор качества: без названий трекеров и сырых заголовков раздач.
                            val summary = state.details?.summary
                            QualityCardRow(QualityCards.cards(state.catalog)) { option ->
                                if (summary != null) {
                                    onPlay(PlayRequest(source = option.source, media = summary, episode = state.episodeRef))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayButtons(state: DetailsUiState, onPlay: (PlayRequest) -> Unit, onFocusTop: () -> Unit) {
    val media = state.details?.summary ?: return
    val quick = state.catalog?.let(QuickPlaySelector::best)
    // Единая кнопка запуска: лучший вариант по умолчанию (1080p + русская озвучка),
    // иначе — подобранная раздача с учётом фильтров.
    val target = quick ?: state.selection?.option
    val resume = state.resumePositionMs
    val focus = remember { FocusRequester() }
    // Позиция > 1 минуты — предлагаем выбор «продолжить / сначала».
    var resumeChoice by remember { mutableStateOf(false) }
    var choiceOption by remember { mutableStateOf<ReleaseOption?>(null) }
    var choicePlayer by remember { mutableStateOf<PlayerType?>(null) }
    // Выключенная кнопка не принимает фокус, поэтому ждём появления вариантов.
    LaunchedEffect(target != null) { if (target != null) runCatching { focus.requestFocus() } }

    fun start(selected: ReleaseOption, player: PlayerType?, fromStart: Boolean) {
        onPlay(
            PlayRequest(
                source = selected.source,
                media = media,
                episode = state.episodeRef,
                player = player,
                startPositionMs = if (fromStart) 0L else null,
            ),
        )
    }

    fun play(selected: ReleaseOption?, player: PlayerType?) {
        if (selected == null) return
        if (resume > RESUME_CHOICE_THRESHOLD_MS) {
            choiceOption = selected
            choicePlayer = player
            resumeChoice = true
        } else {
            start(selected, player, fromStart = false)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Фокус пультом на верхние кнопки прокручивает список в самый верх,
        // чтобы аннотация и постер снова были полностью видны.
        Row(
            modifier = Modifier.onFocusChanged { if (it.hasFocus) onFocusTop() },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvButton(
                text = if (resume > 0) "Продолжить с ${formatTime(resume)}" else "Смотреть",
                onClick = { play(target, null) },
                modifier = Modifier.focusRequester(focus),
                primary = true,
                enabled = target != null,
            )
            val warning = LanguageWarning.forCatalog(state.catalog, state.audioLanguage, media.originalLanguage)
            if (warning != null) ForeignLanguageBadge(warning)
        }
        if (target != null) {
            Text(
                text = listOfNotNull(
                    target.quality.label,
                    "HDR".takeIf { target.hdr },
                    "Dolby Vision".takeIf { target.dolbyVision },
                    target.voiceovers.joinToString { it.label },
                    target.sizeBytes?.let(::formatSize),
                ).joinToString(" · "),
                color = TopikColors.TextSecondary,
            )
        }
    }

    if (resumeChoice) {
        ResumeDialog(
            positionMs = resume,
            onContinue = {
                resumeChoice = false
                choiceOption?.let { start(it, choicePlayer, fromStart = false) }
            },
            onStartOver = {
                resumeChoice = false
                choiceOption?.let { start(it, choicePlayer, fromStart = true) }
            },
            onDismiss = { resumeChoice = false },
        )
    }
}

/** Порог, после которого показываем выбор «продолжить / смотреть сначала». */
private const val RESUME_CHOICE_THRESHOLD_MS = 30_000L

/** Сообщение об отсутствии вариантов; при проблемах источников добавляет диагностику. */
private fun emptyReleasesMessage(notice: String?): String =
    if (notice.isNullOrBlank()) {
        "Варианты для просмотра не найдены"
    } else {
        "Варианты для просмотра не найдены\n\nНе удалось получить ответ от источников:\n$notice"
    }
