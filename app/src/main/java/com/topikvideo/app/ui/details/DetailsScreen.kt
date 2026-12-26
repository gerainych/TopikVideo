package com.topikvideo.app.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.ui.components.LoadingView
import com.topikvideo.app.ui.components.MessageView
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.formatSize
import com.topikvideo.app.ui.components.formatTime
import com.topikvideo.app.ui.playback.PlayRequest
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.screenPadding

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
    Box(Modifier.fillMaxSize()) {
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
            item { PlayButtons(state, onPlay) }
            item { EpisodePicker(state, { viewModel.selectSeason(it) }, viewModel::selectEpisode) }
            item {
                val selection = state.selection
                val error = state.releasesError
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        state.releasesLoading -> LoadingView()
                        error != null -> {
                            MessageView(error, actionLabel = "Повторить", onAction = viewModel::loadReleases)
                            TvButton("Настройки", onSettings)
                        }
                        selection?.option == null -> MessageView(emptyReleasesMessage(state.releasesNotice))
                        else -> ReleaseChips(selection, viewModel::setFilter)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayButtons(state: DetailsUiState, onPlay: (PlayRequest) -> Unit) {
    val media = state.details?.summary ?: return
    val option = state.selection?.option
    val resume = state.resumePositionMs
    val focus = remember { FocusRequester() }
    // Позиция > 1 минуты — предлагаем выбор «продолжить / сначала».
    var resumeChoice by remember { mutableStateOf(false) }
    var choicePlayer by remember { mutableStateOf<PlayerType?>(null) }
    // Выключенная кнопка не принимает фокус, поэтому ждём появления вариантов.
    LaunchedEffect(option != null) { if (option != null) runCatching { focus.requestFocus() } }

    fun start(player: PlayerType?, fromStart: Boolean) {
        val selected = option ?: return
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

    fun play(player: PlayerType?) {
        if (option == null) return
        if (resume > RESUME_CHOICE_THRESHOLD_MS) {
            choicePlayer = player
            resumeChoice = true
        } else {
            start(player, fromStart = false)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TvButton(
                text = if (resume > 0) "Продолжить с ${formatTime(resume)}" else "Смотреть",
                onClick = { play(null) },
                modifier = Modifier.focusRequester(focus),
                primary = true,
                enabled = option != null,
            )
            TvButton("Открыть в Vimu", { play(PlayerType.VIMU) }, enabled = option != null)
        }
        if (option != null) {
            Text(
                text = listOfNotNull(
                    option.quality.label,
                    "HDR".takeIf { option.hdr },
                    "Dolby Vision".takeIf { option.dolbyVision },
                    option.voiceovers.joinToString { it.label },
                    option.sizeBytes?.let(::formatSize),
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
                start(choicePlayer, fromStart = false)
            },
            onStartOver = {
                resumeChoice = false
                start(choicePlayer, fromStart = true)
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
