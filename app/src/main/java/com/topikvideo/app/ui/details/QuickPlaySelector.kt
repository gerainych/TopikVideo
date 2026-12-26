package com.topikvideo.app.ui.details

import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.domain.model.VideoQuality

/**
 * Выбор «лучшей» раздачи для кнопки «Быстрый просмотр».
 *
 * Приоритет: 1080p без экранки (CAMRip/TS) → русская озвучка → максимум сидов.
 * Если точной комбинации 1080p + RUS нет, берём самую сидируемую раздачу
 * с русской озвучкой, а в крайнем случае — просто самую сидируемую.
 */
object QuickPlaySelector {

    fun best(catalog: ReleaseCatalog): ReleaseOption? {
        val all = catalog.groups.flatMap { group -> group.voiceovers.flatMap { it.options } }
            .distinctBy { it.id }
        if (all.isEmpty()) return null

        val fullHd = all.filter { it.quality == VideoQuality.FULL_HD && !it.camrip }
        val russian = all.filter { it.hasRussian }

        return mostSeeded(fullHd.filter { it.hasRussian })
            ?: mostSeeded(fullHd)
            ?: mostSeeded(russian)
            ?: mostSeeded(all)
    }

    private fun mostSeeded(options: List<ReleaseOption>): ReleaseOption? =
        options.maxWithOrNull(
            compareBy({ it.seeders }, { if (it.hdr || it.dolbyVision) 1 else 0 }),
        )
}
