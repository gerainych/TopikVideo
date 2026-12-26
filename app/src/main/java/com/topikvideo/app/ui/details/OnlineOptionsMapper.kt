package com.topikvideo.app.ui.details

import com.topikvideo.app.data.release.QualityParser
import com.topikvideo.app.data.release.VoiceoverParser
import com.topikvideo.app.domain.model.OnlineStream
import com.topikvideo.app.domain.model.PlaybackSource
import com.topikvideo.app.domain.model.ReleaseOption

/** Превращает прямой онлайн-поток в вариант просмотра с бейджем «[Онлайн]». */
object OnlineOptionsMapper {

    fun toOption(stream: OnlineStream): ReleaseOption {
        val quality = QualityParser.parse(listOf(stream.quality, stream.title).joinToString(" "))
        return ReleaseOption(
            id = "online-${stream.url.hashCode()}",
            quality = quality.quality,
            hdr = quality.hdr,
            dolbyVision = quality.dolbyVision,
            voiceovers = VoiceoverParser.parse("${stream.voice} ${stream.title}"),
            sizeBytes = null,
            isSeasonPack = false,
            source = PlaybackSource.Online(stream.url, stream.headers),
            seeders = 0,
            online = true,
            title = "[Онлайн] ${stream.title}".trim(),
        )
    }
}
