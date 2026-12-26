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

/**
 * Полный список всех найденных раздач под главной кнопкой (как в v1.1.6):
 * каждая раздача — отдельная карточка с названием, качеством и озвучкой.
 */
fun LazyListScope.releaseItems(state: DetailsUiState, onPlay: (ReleaseOption) -> Unit) {
    // Онлайн-потоки от JS-парсеров показываются первыми в том же едином списке источников.
    val torrentOptions = state.catalog?.groups
        ?.flatMap { group -> group.voiceovers.flatMap { it.options } }
        .orEmpty()
    val options = (state.onlineOptions + torrentOptions).distinctBy { it.id }
    if (options.isEmpty()) return

    item {
        Text("Найденные раздачи", style = MaterialTheme.typography.titleSmall, color = TopikColors.TextSecondary)
    }
    items(options, key = { it.id }) { option ->
        ReleaseCard(option, onPlay)
    }
}

@Composable
private fun ReleaseCard(option: ReleaseOption, onPlay: (ReleaseOption) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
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
                .background(
                    if (option.online) TopikColors.Accent
                    else ReleaseSpeed.tier(option.seeders, option.sizeBytes).color,
                ),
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
                maxLines = 2,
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
            }
        }
    }
}

/** Название раздачи с индексатора; при отсутствии — описание по качеству и озвучке. */
private fun optionTitle(option: ReleaseOption): String =
    option.title.trim().takeIf { it.isNotBlank() }
        ?: listOfNotNull(
            option.quality.label,
            "HDR".takeIf { option.hdr },
            "Dolby Vision".takeIf { option.dolbyVision },
            option.voiceovers.joinToString { it.label }.takeIf { it.isNotBlank() },
        ).joinToString(" · ")

private fun optionDetails(option: ReleaseOption): String = listOfNotNull(
    "Онлайн".takeIf { option.online },
    option.quality.label,
    "HDR".takeIf { option.hdr },
    "Dolby Vision".takeIf { option.dolbyVision },
    option.voiceovers.joinToString { it.label }.takeIf { it.isNotBlank() },
    option.sizeBytes?.let(::formatSize),
    "сезон целиком".takeIf { option.isSeasonPack },
).joinToString(" · ").ifBlank { "Раздача" }
