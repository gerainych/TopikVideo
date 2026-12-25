package com.topikvideo.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.ui.components.LoadingView
import com.topikvideo.app.ui.components.MediaPosterCard
import com.topikvideo.app.ui.components.MessageView
import com.topikvideo.app.ui.components.PosterWidth
import com.topikvideo.app.ui.components.TopikTextField
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.components.caption
import com.topikvideo.app.ui.theme.screenPadding

@Composable
fun SearchScreen(onOpenMedia: (MediaSummary) -> Unit, viewModel: SearchViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recentQueries.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val side = screenPadding()

    // Фокус на поле только до первого поиска, иначе при возврате всплывает клавиатура.
    LaunchedEffect(Unit) { if (state.results == null) runCatching { focus.requestFocus() } }

    Column(Modifier.fillMaxSize().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopikTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Название фильма или сериала",
                imeAction = ImeAction.Search,
                onSubmit = { viewModel.search() },
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            TvButton("Найти", { viewModel.search() }, primary = true)
        }
        if (recent.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = side, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(recent) { query -> TvChip(query, selected = false, onClick = { viewModel.search(query) }) }
                item { TvButton("Очистить историю", viewModel::clearHistory) }
            }
        }
        when {
            state.loading -> LoadingView()
            state.error != null -> MessageView(
                text = state.error.orEmpty(),
                actionLabel = "Повторить",
                onAction = { viewModel.search() },
            )
            state.results?.isEmpty() == true -> MessageView("Ничего не найдено")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(PosterWidth),
                contentPadding = PaddingValues(horizontal = side, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(state.results.orEmpty(), key = { "${it.type}:${it.id}" }) { media ->
                    MediaPosterCard(
                        title = media.title,
                        posterUrl = media.posterUrl,
                        subtitle = media.caption(),
                        onClick = { onOpenMedia(media) },
                    )
                }
            }
        }
    }
}
