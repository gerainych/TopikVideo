package com.topikvideo.app.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.domain.model.VideoQuality
import com.topikvideo.app.ui.components.WhiteFocusSurface
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.tvClickable

/** Компактная кнопка качества: разрешение, цвет скорости и лучшая раздача категории. */
data class QualityCard(
    val quality: VideoQuality,
    val label: String,
    val tier: SpeedTier,
    val option: ReleaseOption?,
)

/**
 * Три кнопки качества (720p, 1080p, 4K). Цвет заливки и верхней полоски отражает
 * скорость лучшей доступной раздачи разрешения; при отсутствии раздач — серый.
 */
object QualityCards {

    private val ORDER = listOf(
        VideoQuality.HD to "720p",
        VideoQuality.FULL_HD to "1080p",
        VideoQuality.UHD_4K to "4K",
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

    /** Лучшая (самая быстрая) раздача разрешения: максимум сидов, при высоком числе — лёгкий файл 3–5 ГБ. */
    fun best(options: List<ReleaseOption>): ReleaseOption? {
        if (options.isEmpty()) return null
        val maxSeeds = options.maxOf { it.seeders }
        val leaders = options.filter { it.seeders >= maxSeeds - SEED_TOLERANCE }
        if (maxSeeds >= HIGH_SEEDS) {
            leaders.firstOrNull { it.seeders >= HIGH_SEEDS && light(it) }?.let { return it }
        }
        return leaders.filter { it.hasRussian }.maxByOrNull { it.seeders }
            ?: leaders.maxByOrNull { it.seeders }
    }

    private const val HIGH_SEEDS = 30
    private const val SEED_TOLERANCE = 5
    private const val LIGHT_MIN_BYTES = 3L * 1024 * 1024 * 1024
    private const val LIGHT_MAX_BYTES = 5L * 1024 * 1024 * 1024

    private fun light(option: ReleaseOption): Boolean =
        option.sizeBytes?.let { it in LIGHT_MIN_BYTES..LIGHT_MAX_BYTES } == true
}

/** Горизонтальный ряд из трёх кнопок качества с удобным фокусом D-Pad. */
@Composable
fun QualityCardRow(cards: List<QualityCard>, onPlay: (ReleaseOption) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        cards.forEach { card ->
            QualityCardView(card, onPlay, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QualityCardView(card: QualityCard, onPlay: (ReleaseOption) -> Unit, modifier: Modifier) {
    Column(modifier = modifier) {
        // Яркая полоска-индикатор скорости лучшей раздачи прямо над верхней границей кнопки.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(card.tier.accent),
        )
        Spacer(Modifier.height(4.dp))
        val available = card.option != null
        WhiteFocusSurface(
            modifier = Modifier.fillMaxWidth(),
            enabled = available,
            restBackground = if (available) card.tier.fill else TopikColors.Card,
            contentPadding = PaddingValues(vertical = 18.dp),
            onClick = { card.option?.let(onPlay) },
        ) { focused ->
            Text(
                text = card.label,
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    focused -> Color.Black
                    available -> TopikColors.TextPrimary
                    else -> TopikColors.TextSecondary
                },
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}
