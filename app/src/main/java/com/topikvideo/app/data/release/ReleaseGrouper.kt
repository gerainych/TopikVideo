package com.topikvideo.app.data.release

import com.topikvideo.app.data.torznab.TorznabItem
import com.topikvideo.app.domain.model.QualityGroup
import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseOption
import com.topikvideo.app.domain.model.VideoQuality
import com.topikvideo.app.domain.model.VoiceoverGroup

/** Группирует раздачи «качество → озвучка», оставляя по одной лучшей на каждый вариант. */
object ReleaseGrouper {

    private class Candidate(val option: ReleaseOption, val seeders: Int)

    /** Экранки и «сырые» копии — не подходят для быстрого просмотра в 1080p. */
    private val CAMRIP = tokenRegex(
        "CAM[ ._-]?Rip|TS|TELESYNC|HDTS|TC|TELECINE|HDCAM|DVB[ ._-]?Rip",
    )

    fun group(items: List<TorznabItem>): ReleaseCatalog {
        val candidates = items
            // Раздачи без источников никогда не запустятся.
            .filter { it.seeders != 0 }
            .filter(ReleaseFilter::isLikelyVideo)
            .sortedByDescending { it.seeders ?: 0 }
            .distinctBy { it.dedupeKey }
            .mapNotNull(::toCandidate)

        val groups = VideoQuality.entries.mapNotNull { quality ->
            val ofQuality = candidates.filter { it.option.quality == quality }
            val voiceovers = ofQuality
                .flatMap { candidate -> candidate.option.voiceovers.map { it to candidate } }
                .groupBy({ it.first }, { it.second })
                .toSortedMap()
                .map { (voiceover, list) -> VoiceoverGroup(voiceover, best(list)) }
            if (voiceovers.isEmpty()) null else QualityGroup(quality, voiceovers)
        }
        return ReleaseCatalog(groups)
    }

    private fun best(candidates: List<Candidate>): List<ReleaseOption> = candidates
        .sortedByDescending { it.seeders }
        .map { it.option }
        .distinctBy { Triple(it.hdr, it.dolbyVision, it.isSeasonPack) }

    private fun toCandidate(item: TorznabItem): Candidate? {
        val source = item.playbackSource() ?: return null
        val quality = QualityParser.parse(item.title)
        val episodes = EpisodeParser.parse(item.title)
        val singleEpisode = episodes.episodes?.let { it.first == it.last } == true
        val isPack = !singleEpisode && (episodes.seasons != null || episodes.episodes != null)
        val option = ReleaseOption(
            id = Integer.toHexString(item.dedupeKey.hashCode()),
            quality = quality.quality,
            hdr = quality.hdr,
            dolbyVision = quality.dolbyVision,
            voiceovers = VoiceoverParser.parse(item.title),
            sizeBytes = item.sizeBytes,
            isSeasonPack = isPack,
            source = source,
            seeders = item.seeders ?: 0,
            camrip = CAMRIP.containsMatchIn(item.title),
            language = LanguageMarkers.detect(item.title),
            title = item.title,
        )
        return Candidate(option, item.seeders ?: 0)
    }
}
