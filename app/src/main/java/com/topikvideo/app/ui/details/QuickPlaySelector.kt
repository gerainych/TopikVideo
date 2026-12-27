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
 * Внутри разрешения приоритет — скорость потока при низкой нагрузке на память и Wi-Fi ТВ:
 *  - мягкий приоритет раздачам с русской озвучкой (остальные не удаляются);
 *  - для 1080p наивысший приоритет сбалансированным файлам 2.5–4.5 ГБ (идеально 3–4 ГБ)
 *    с seeds >= 8 — дальше сортировка по максимальному числу сидов.
 */
object QuickPlaySelector {

    /** Сбалансированный вес: не «полтора гига» и не тяжёлые ремуксы на 15–40 ГБ. */
    private const val BALANCE_MIN_BYTES = 2_684_354_560L // 2.5 ГБ
    private const val BALANCE_MAX_BYTES = 4_831_838_208L // 4.5 ГБ
    private const val BALANCE_MIN_SEEDS = 8

    fun best(catalog: ReleaseCatalog): ReleaseOption? {
        val raw = catalog.groups.flatMap { group -> group.voiceovers.flatMap { it.options } }
            .distinctBy { it.id }
        if (raw.isEmpty()) return null
        // Экранки (CAMRip/TS) исключаем, если есть нормальные релизы.
        val all = raw.filter { !it.camrip }.ifEmpty { raw }

        val quality = preferredQuality(all)
        val pool = if (quality != null) all.filter { it.quality == quality } else all
        return pick(pool, quality) ?: mostSeeded(pool)
    }

    /** 1080p по умолчанию, затем 720p, затем 4K; если ничего — любое качество. */
    private fun preferredQuality(all: List<ReleaseOption>): VideoQuality? = when {
        all.any { it.quality == VideoQuality.FULL_HD } -> VideoQuality.FULL_HD
        all.any { it.quality == VideoQuality.HD } -> VideoQuality.HD
        all.any { it.quality == VideoQuality.UHD_4K } -> VideoQuality.UHD_4K
        else -> null
    }

    private fun pick(pool: List<ReleaseOption>, quality: VideoQuality?): ReleaseOption? {
        if (pool.isEmpty()) return null
        val balanced = { o: ReleaseOption -> o.sizeBytes?.let { it in BALANCE_MIN_BYTES..BALANCE_MAX_BYTES } == true }

        val priorities: List<(ReleaseOption) -> Boolean> = buildList {
            if (quality == VideoQuality.FULL_HD) {
                add { it.hasRussian && balanced(it) && it.seeders >= BALANCE_MIN_SEEDS }
                add { balanced(it) && it.seeders >= BALANCE_MIN_SEEDS }
                add { it.hasRussian && balanced(it) }
                add { balanced(it) }
            }
            add { it.hasRussian }
            add { true }
        }

        for (priority in priorities) {
            val subset = pool.filter(priority)
            if (subset.isNotEmpty()) return mostSeeded(subset)
        }
        return null
    }

    private fun mostSeeded(options: List<ReleaseOption>): ReleaseOption? =
        options.maxWithOrNull(
            compareBy({ it.seeders }, { if (it.hdr || it.dolbyVision) 1 else 0 }),
        )
}
