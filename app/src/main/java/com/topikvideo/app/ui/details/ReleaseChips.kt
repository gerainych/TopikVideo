package com.topikvideo.app.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.components.WhiteFocusSurface
import com.topikvideo.app.ui.theme.TopikColors

/** Выбор сезона и серии. */
@Composable
fun EpisodePicker(state: DetailsUiState, onSeason: (Int) -> Unit, onEpisode: (Int) -> Unit) {
    val details = state.details ?: return
    if (!state.isShow) return
    ChipRow("Сезон") {
        items(details.seasons) { season ->
            DetailsChip("${season.number}", season.number == state.season, { onSeason(season.number) })
        }
    }
    ChipRow("Серия") {
        items(state.episodes) { number ->
            DetailsChip("$number", number == state.episode, { onEpisode(number) })
        }
    }
}

/** Кнопка сезона/серии: при фокусе D-Pad — сплошной белый фон с тёмным текстом. */
@Composable
private fun DetailsChip(text: String, selected: Boolean, onClick: () -> Unit) {
    WhiteFocusSurface(
        shape = RoundedCornerShape(14.dp),
        restBackground = if (selected) TopikColors.Accent else TopikColors.FieldBackground,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        onClick = onClick,
    ) { focused ->
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = if (focused) Color.Black else if (selected) TopikColors.AccentOn else TopikColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** Фильтры «Качество» и «Озвучка»; повторное нажатие снимает выбор. */
@Composable
fun ReleaseChips(selection: ReleaseSelection, onFilter: (ReleaseFilterState) -> Unit) {
    val filter = selection.filter
    ChipRow("Качество") {
        items(selection.qualities) { quality ->
            val selected = filter.quality == quality
            TvChip(quality.label, selected, { onFilter(filter.copy(quality = quality.takeUnless { selected })) })
        }
        if (selection.hasHdr) {
            item { TvChip("HDR", filter.hdr, { onFilter(filter.copy(hdr = !filter.hdr)) }) }
        }
    }
    ChipRow("Озвучка") {
        items(selection.voiceovers) { voiceover ->
            val selected = filter.voiceover == voiceover
            TvChip(voiceover.label, selected, { onFilter(filter.copy(voiceover = voiceover.takeUnless { selected })) })
        }
    }
}

@Composable
private fun ChipRow(title: String, content: LazyListScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = TopikColors.TextSecondary)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}
