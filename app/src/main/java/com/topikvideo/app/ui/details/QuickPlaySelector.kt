package com.topikvideo.app.ui.details

import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.domain.model.VideoQuality

/**
 * Умный подбор «лучшего» файла для кнопки «Смотреть»/«Продолжить».
 *
 * Разрешение по умолчанию: 1080p (быстрый старт, лёгкая нагрузка на ТВ),
 * если 1080p нет — 720p, затем 4K.
 *
 * Главный критерий внутри разрешения — максимальное число сидов (seeds): так поток
 * стартует за 1–2 секунды, как в HD VideoBox. Размер 3–5 ГБ учитывается лишь как
 * дополнительный фактор при примерно равном высоком числе сидов (seeds >= 30).
 * Русская озвучка и HDR/DV — мягкие приоритеты при прочих равных.
 */
object QuickPlaySelector {

    /** Высокое число сидов: раздача точно стартует быстро. */
    private const val HIGH_SEEDS = 30

    /** «Примерно равное» число сидов: в пределах этого допуска от максимума. */
    private const val SEED_TOLERANCE = 5

    /** Лёгкий файл: быстрый старт при высоком числе сидов. */
    private const val LIGHT_MIN_BYTES = 3L * 1024 * 1024 * 1024 // 3 ГБ
    private const val LIGHT_MAX_BYTES = 5L * 1024 * 1024 * 1024 // 5 ГБ

    fun best(catalog: ReleaseCatalog): ReleaseOption? {
        val raw = catalog.groups.flatMap { group -> group.voiceovers.flatMap { it.options } }
            .distinctBy { it.id }
        if (raw.isEmpty()) return null
        // Экранки (CAMRip/TS) исключаем, если есть нормальные релизы.
        val all = raw.filter { !it.camrip }.ifEmpty { raw }

        val quality = preferredQuality(all)
        val pool = if (quality != null) all.filter { it.quality == quality } else all
        return pick(pool)
    }

    /** 1080p по умолчанию, затем 720p, затем 4K; если ничего — любое качество. */
    private fun preferredQuality(all: List<ReleaseOption>): VideoQuality? = when {
        all.any { it.quality == VideoQuality.FULL_HD } -> VideoQuality.FULL_HD
        all.any { it.quality == VideoQuality.HD } -> VideoQuality.HD
        all.any { it.quality == VideoQuality.UHD_4K } -> VideoQuality.UHD_4K
        else -> null
    }

    private fun pick(pool: List<ReleaseOption>): ReleaseOption? {
        if (pool.isEmpty()) return null
        val maxSeeds = pool.maxOf { it.seeders }
        // Лидеры по числу сидов — основа быстрого старта.
        val leaders = pool.filter { it.seeders >= maxSeeds - SEED_TOLERANCE }
        // При высоком числе сидов лёгкий файл 3–5 ГБ стартует быстрее тяжёлого ремукса.
        if (maxSeeds >= HIGH_SEEDS) {
            leaders.firstOrNull { it.seeders >= HIGH_SEEDS && balanced(it) }?.let { return it }
        }
        return leaders.sortedWith(
            compareByDescending<ReleaseOption> { it.hasRussian }
                .thenByDescending { it.seeders }
                .thenByDescending { it.hdr || it.dolbyVision },
        ).first()
    }

    private fun balanced(option: ReleaseOption): Boolean =
        option.sizeBytes?.let { it in LIGHT_MIN_BYTES..LIGHT_MAX_BYTES } == true
}
