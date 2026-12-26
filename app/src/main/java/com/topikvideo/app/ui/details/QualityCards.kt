package com.topikvideo.app.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.domain.model.VideoQuality
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.tvClickable

/** Карточка качества: разрешение, цвет скорости и лучшая раздача категории. */
data class QualityCard(
    val quality: VideoQuality,
    val label: String,
    val tier: SpeedTier,
    val option: ReleaseOption?,
)

/** Группирует раздачи строго по разрешению; пустое качество показывается серым. */
object QualityCards {

    private val ORDER = listOf(
        VideoQuality.UHD_4K to "2160p (4K)",
        VideoQuality.FULL_HD to "1080p",
        VideoQuality.HD to "720p",
    )

    fun cards(catalog: ReleaseCatalog?): List<QualityCard> {
        val all = catalog?.groups.orEmpty()
            .flatMap { group -> group.voiceovers.flatMap { it.options } }
            .distinctBy { it.id }
        return ORDER.map { (quality, label) ->
            val best = best(all.filter { it.quality == quality })
            QualityCard(
                quality = quality,
                label = label,
                tier = best?.let { ReleaseSpeed.tier(it.seeders, it.sizeBytes) } ?: SpeedTier.DEAD,
                option = best,
            )
        }
    }

    /** Лучшая (самая быстрая) раздача разрешения с приоритетом русской озвучки. */
    fun best(options: List<ReleaseOption>): ReleaseOption? =
        options.filter { it.hasRussian }.maxByOrNull { it.seeders }
            ?: options.maxByOrNull { it.seeders }
}

/** Горизонтальный ряд карточек качества с полосой-индикатором скорости над каждой. */
@Composable
fun QualityCardRow(cards: List<QualityCard>, onPlay: (ReleaseOption) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        cards.forEach { card ->
            QualityCardView(card, onPlay, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QualityCardView(card: QualityCard, onPlay: (ReleaseOption) -> Unit, modifier: Modifier) {
    Column(modifier = modifier) {
        // Чёткая полоса-индикатор скорости лучшей раздачи прямо над верхней границей карточки.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(card.tier.color),
        )
        Spacer(Modifier.height(4.dp))
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .tvClickable(shape, enabled = card.option != null, onClick = { card.option?.let(onPlay) })
                .background(TopikColors.Card)
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = card.label,
                style = MaterialTheme.typography.titleMedium,
                color = if (card.option != null) TopikColors.TextPrimary else TopikColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}
