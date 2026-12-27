package com.topikvideo.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.data.history.WatchHistoryEntity
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.ui.components.MediaPosterCard
import com.topikvideo.app.ui.components.PosterWidth
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.components.caption
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.screenPadding

/** Жанры для фильтра главного экрана. null — «Все» (сброс фильтра). */
object HomeGenres {
    data class Genre(val id: Int?, val label: String)

    val ALL: List<Genre> = listOf(
        Genre(null, "Все"),
        Genre(9648, "Детектив"),
        Genre(10749, "Мелодрама"),
        Genre(27, "Ужасы"),
        Genre(35, "Комедия"),
        Genre(10751, "Семейные"),
        Genre(16, "Мультфильмы"),
        Genre(53, "Триллеры"),
        Genre(878, "Фантастика"),
        Genre(12, "Приключения"),
        Genre(99, "Документальные"),
    )
}

/** Компактная прокручиваемая полоса фильтр-кнопок по жанрам (D-Pad). */
@Composable
fun GenreFilterBar(selectedId: Int?, onSelect: (Int?) -> Unit, loading: Boolean = false) {
    Column {
        RowTitle(if (loading) "Жанры · загрузка…" else "Жанры")
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = screenPadding(), vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(HomeGenres.ALL, key = { it.id?.toString() ?: "all" }) { genre ->
                TvChip(
                    text = genre.label,
                    selected = selectedId == genre.id,
                    onClick = { onSelect(genre.id) },
                )
            }
        }
    }
}

@Composable
fun MediaRow(
    title: String,
    items: List<MediaSummary>,
    onOpen: (MediaSummary) -> Unit,
    loadingMore: Boolean = false,
    onLoadMore: (() -> Unit)? = null,
) {
    if (items.isEmpty() && onLoadMore == null) return
    Column {
        RowTitle(title)
        CardRow {
            items(items.distinctBy { "${it.type}:${it.id}" }, key = { "${it.type}:${it.id}" }) { media ->
                MediaPosterCard(
                    title = media.title,
                    posterUrl = media.posterUrl,
                    subtitle = media.caption(),
                    onClick = { onOpen(media) },
                    modifier = Modifier.width(PosterWidth),
                )
            }
            if (onLoadMore != null) {
                // Ключ зависит от числа карточек: новая страница пересоздаёт индикатор
                // и снова запускает догрузку, если он ещё виден.
                item(key = "load-more-${items.size}") {
                    LaunchedEffect(items.size) { onLoadMore() }
                    LoadMoreIndicator(loading = loadingMore)
                }
            }
        }
    }
}

/** Индикатор подгрузки в конце ленты (не сдвигает карточки, занимает их место). */
@Composable
private fun LoadMoreIndicator(loading: Boolean) {
    Box(
        modifier = Modifier.size(PosterWidth, PosterWidth * 1.5f),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = TopikColors.Accent, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
fun ContinueWatchingRow(
    entries: List<WatchHistoryEntity>,
    onOpen: (WatchHistoryEntity) -> Unit,
    onRemove: (WatchHistoryEntity) -> Unit,
) {
    if (entries.isEmpty()) return
    Column {
        RowTitle("Продолжить просмотр")
        CardRow {
            items(entries, key = { it.key }) { entry ->
                Column(Modifier.width(PosterWidth), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaPosterCard(
                        title = entry.title,
                        posterUrl = entry.posterUrl,
                        subtitle = if (entry.season != null && entry.episode != null) {
                            "Сезон ${entry.season} · Серия ${entry.episode}"
                        } else {
                            ""
                        },
                        progress = entry.progress,
                        onClick = { onOpen(entry) },
                    )
                    TvChip("✕ Убрать", selected = false, onClick = { onRemove(entry) })
                }
            }
        }
    }
}

@Composable
private fun RowTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(horizontal = screenPadding()),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
    )
}

/** Отступы внутри ленты оставляют место увеличенной карточке в фокусе. */
@Composable
private fun CardRow(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = screenPadding(), vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
