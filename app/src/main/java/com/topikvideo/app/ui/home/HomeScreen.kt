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

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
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
            TvButton("Поиск", actions.onSearch, Modifier.focusRequester(focus))
            TvButton("Вставить Magnet", actions.onMagnet)
            TvButton("Настройки", actions.onSettings)
            TvButton(
                text = if (loading) "Обновление…" else "Обновить",
                onClick = onRefresh,
                enabled = !loading,
            )
        }
    }
}
