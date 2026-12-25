package com.topikvideo.app.ui.details

import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.domain.model.VideoQuality
import com.topikvideo.app.domain.model.Voiceover

/** Выбор зрителя; null — «не важно». */
data class ReleaseFilterState(
    val quality: VideoQuality? = null,
    val hdr: Boolean = false,
    val voiceover: Voiceover? = null,
)

/** Доступные чипы и подходящий вариант с учётом фильтров. */
data class ReleaseSelection(
    val qualities: List<VideoQuality>,
    val hasHdr: Boolean,
    val voiceovers: List<Voiceover>,
    val filter: ReleaseFilterState,
    val option: ReleaseOption?,
)

object ReleaseSelector {

    fun select(catalog: ReleaseCatalog, wanted: ReleaseFilterState): ReleaseSelection {
        val all = catalog.groups.flatMap { group -> group.voiceovers.flatMap { it.options } }.distinctBy { it.id }
        val qualities = catalog.groups.map { it.quality }
        val quality = wanted.quality?.takeIf { it in qualities }
        val byQuality = all.filter { quality == null || it.quality == quality }
        val hasHdr = byQuality.any { it.isHdr }
        val hdr = wanted.hdr && hasHdr
        val byHdr = byQuality.filter { !hdr || it.isHdr }
        val voiceovers = byHdr.flatMap { it.voiceovers }.distinct().sorted()
        val voiceover = wanted.voiceover?.takeIf { it in voiceovers }
        val matching = byHdr.filter { voiceover == null || voiceover in it.voiceovers }
        // По умолчанию 1080p: стартует быстрее 4K и подходит большинству экранов.
        val option = matching.firstOrNull { quality == null && it.quality == VideoQuality.FULL_HD }
            ?: matching.firstOrNull()
        return ReleaseSelection(qualities, hasHdr, voiceovers, ReleaseFilterState(quality, hdr, voiceover), option)
    }

    private val ReleaseOption.isHdr: Boolean get() = hdr || dolbyVision
}
