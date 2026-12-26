package com.topikvideo.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.topikvideo.app.data.history.WatchHistoryEntity
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.ui.components.LoadingView
import com.topikvideo.app.ui.components.MessageView
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.screenPadding
import com.topikvideo.app.ui.voice.VoiceQueryBus
import com.topikvideo.app.ui.voice.rememberVoiceInput
import android.view.KeyEvent as AndroidKeyEvent

class HomeActions(
    val onSearch: () -> Unit,
    val onMagnet: () -> Unit,
    val onSettings: () -> Unit,
    val onOpenMedia: (MediaSummary) -> Unit,
    val onOpenHistory: (WatchHistoryEntity) -> Unit,
)

@Composable
fun HomeScreen(actions: HomeActions, viewModel: HomeViewModel = viewModel()) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val history by viewModel.continueWatching.collectAsStateWithLifecycle()
    val tmdbDump by com.topikvideo.app.data.tmdb.TmdbDiagnostics.dump.collectAsStateWithLifecycle()
    // Голосовой ввод на главной: распознанное уходит в поиск.
    val voice = rememberVoiceInput { text ->
        VoiceQueryBus.post(text)
        actions.onSearch()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp)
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar(actions, loading = catalog.loading, onRefresh = viewModel::retry)
        ContinueWatchingRow(history, actions.onOpenHistory) { viewModel.removeFromHistory(it.key) }
        if (catalog.loading) LoadingView()
        catalog.error?.let {
            MessageView(
                text = "$it\n\n--- Диагностика TMDB ---\n$tmdbDump",
                actionLabel = "Повторить",
                onAction = viewModel::retry,
            )
        }
        MediaRow(
            title = "Новинки кино",
            items = catalog.newMovies,
            onOpen = actions.onOpenMedia,
            loadingMore = catalog.freshLoadingMore,
            onLoadMore = if (catalog.freshHasMore) viewModel::loadMoreFresh else null,
        )
        MediaRow(
            title = "Новые сериалы",
            items = catalog.newShows,
            onOpen = actions.onOpenMedia,
            loadingMore = catalog.freshLoadingMore,
            onLoadMore = if (catalog.freshHasMore) viewModel::loadMoreFresh else null,
        )
        MediaRow(
            title = "Популярное",
            items = catalog.popular,
            onOpen = actions.onOpenMedia,
            loadingMore = catalog.popularLoadingMore,
            onLoadMore = if (catalog.popularHasMore) viewModel::loadMorePopular else null,
        )
        // Нижняя кнопка обновления: удобно на пульте после просмотра лент.
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TvButton(
                text = if (catalog.loading) "Обновление…" else "Обновить",
                onClick = viewModel::retry,
                enabled = !catalog.loading,
                modifier = Modifier.padding(horizontal = screenPadding()),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopBar(actions: HomeActions, loading: Boolean, onRefresh: () -> Unit) {
    val strings = com.topikvideo.app.data.settings.LocalAppStrings.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "TopikVideo",
            style = MaterialTheme.typography.headlineMedium,
            color = TopikColors.Accent,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvButton(strings.search, actions.onSearch, Modifier.focusRequester(focus))
            TvButton(strings.magnet, actions.onMagnet)
            TvButton(strings.settings, actions.onSettings)
            TvButton(
                text = if (loading) strings.updating else strings.refresh,
                onClick = onRefresh,
                enabled = !loading,
            )
        }
    }
}
