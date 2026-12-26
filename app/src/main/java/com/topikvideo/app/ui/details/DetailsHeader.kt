package com.topikvideo.app.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.topikvideo.app.domain.model.MediaDetails
import com.topikvideo.app.ui.components.formatRating
import com.topikvideo.app.ui.components.rememberTmdbImage
import com.topikvideo.app.ui.theme.TopikColors

/** Фоновый арт с затемнением под текстом. При отсутствии/ошибке фона берётся постер. */
@Composable
fun Backdrop(backdropUrl: String?, posterUrl: String?) {
    var failed by remember(backdropUrl) { mutableStateOf(false) }
    val source = if (!failed && !backdropUrl.isNullOrBlank()) backdropUrl else posterUrl
    Box(Modifier.fillMaxSize().background(TopikColors.Background)) {
        AsyncImage(
            model = rememberTmdbImage(source, backdrop = true),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onError = { failed = true },
        )
        // Плавный тёмный градиент: сверху светлее, к низу темнее — текст и кнопки читаемы.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to TopikColors.Background.copy(alpha = 0.45f),
                    0.55f to TopikColors.Background.copy(alpha = 0.82f),
                    1f to TopikColors.Background.copy(alpha = 0.97f),
                ),
            ),
        )
    }
}

/** Постер, название, год, рейтинг и описание. */
@Composable
fun DetailsHeader(details: MediaDetails) {
    val summary = details.summary
    val narrow = LocalConfiguration.current.screenWidthDp < 600
    val facts = listOfNotNull(
        summary.year?.toString(),
        summary.rating?.let(::formatRating),
        details.runtimeMinutes?.let { "$it мин" },
        details.genres.take(3).joinToString().takeIf { it.isNotEmpty() },
    ).joinToString(" · ")

    Row(horizontalArrangement = Arrangement.spacedBy(if (narrow) 16.dp else 32.dp)) {
        AsyncImage(
            model = rememberTmdbImage(summary.posterUrl),
            contentDescription = summary.title,
            modifier = Modifier
                .width(if (narrow) 110.dp else 200.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(TopikColors.Card),
            contentScale = ContentScale.Crop,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = summary.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(facts, style = MaterialTheme.typography.bodyLarge, color = TopikColors.TextSecondary)
            Text(
                text = summary.overview,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = if (narrow) 8 else 7,
                overflow = TextOverflow.Ellipsis,
                // Аннотация фокусируема: пультом можно прокрутить её к себе и прочитать.
                modifier = Modifier.focusable(),
            )
        }
    }
}
