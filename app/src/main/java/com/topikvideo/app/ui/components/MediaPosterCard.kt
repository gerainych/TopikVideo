package com.topikvideo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.tvClickable

val PosterWidth = 150.dp

/** Карточка с постером; [progress] рисует полосу просмотра. */
@Composable
fun MediaPosterCard(
    title: String,
    posterUrl: String?,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .tvClickable(RoundedCornerShape(12.dp), onClick = onClick)
                .background(TopikColors.Card),
        ) {
            // Название под постером видно, пока картинка не загрузилась или отсутствует.
            Text(
                text = title,
                modifier = Modifier.align(Alignment.Center).padding(8.dp),
                color = TopikColors.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 4,
            )
            AsyncImage(
                model = rememberTmdbImage(posterUrl),
                contentDescription = title,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            if (progress != null) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().height(6.dp)
                        .background(TopikColors.Outline),
                ) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(TopikColors.Accent))
                }
            }
        }
        Text(
            text = title,
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TopikColors.TextSecondary,
            maxLines = 1,
        )
    }
}
