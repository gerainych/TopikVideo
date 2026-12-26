package com.topikvideo.app.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.ui.components.formatSize
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.tvClickable

/** Раздачи под главной кнопкой: карточки с цветовой полоской скорости и бейджем языка. */
fun LazyListScope.releaseItems(state: DetailsUiState, onPlay: (ReleaseOption) -> Unit) {
    val catalog = state.catalog ?: return
    val options = catalog.groups
        .flatMap { group -> group.voiceovers.flatMap { it.options } }
        .distinctBy { it.id }
    if (options.isEmpty()) return

    item {
        Text("Раздачи", style = MaterialTheme.typography.titleSmall, color = TopikColors.TextSecondary)
    }
    val tmdbOriginal = state.details?.summary?.originalLanguage
    items(options, key = { it.id }) { option ->
        ReleaseCard(option, state.audioLanguage, tmdbOriginal, onPlay)
    }
}

@Composable
private fun ReleaseCard(
    option: ReleaseOption,
    audioLanguage: String,
    tmdbOriginal: String?,
    onPlay: (ReleaseOption) -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val warning = LanguageWarning.forOption(option, audioLanguage, tmdbOriginal)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tvClickable(shape, onClick = { onPlay(option) })
            .background(TopikColors.Card),
    ) {
        // Тонкая полоска сверху: цвет ожидаемой скорости/стабильности потока.
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(ReleaseSpeed.tier(option.seeders, option.sizeBytes).color),
        )
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = optionTitle(option),
                style = MaterialTheme.typography.titleMedium,
                color = TopikColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = optionDetails(option),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TopikColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (warning != null) ForeignLanguageBadge(warning)
            }
        }
    }
}

private fun optionTitle(option: ReleaseOption): String = listOfNotNull(
    option.quality.label,
    "HDR".takeIf { option.hdr },
    "Dolby Vision".takeIf { option.dolbyVision },
    option.voiceovers.joinToString { it.label }.takeIf { it.isNotBlank() },
).joinToString(" · ")

private fun optionDetails(option: ReleaseOption): String = listOfNotNull(
    option.sizeBytes?.let(::formatSize),
    "сезон целиком".takeIf { option.isSeasonPack },
).joinToString(" · ").ifBlank { "Раздача" }

/** Заметный бейдж-предупреждение о другом языке видео. */
@Composable
fun ForeignLanguageBadge(text: String) {
    Box(
        modifier = Modifier
            .background(TopikColors.Error.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TopikColors.Error,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
        )
    }
}
