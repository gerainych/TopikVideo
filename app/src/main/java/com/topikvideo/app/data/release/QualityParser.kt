package com.topikvideo.app.data.release

import com.topikvideo.app.domain.model.VideoQuality

data class ParsedQuality(val quality: VideoQuality, val hdr: Boolean, val dolbyVision: Boolean)

/** Извлекает разрешение и HDR/Dolby Vision из названия раздачи. */
object QualityParser {

    private val P2160 = tokenRegex("2160[piр]")
    private val P1080 = tokenRegex("1080[piр]|full[ ._-]?hd")
    private val P720 = tokenRegex("720[piр]")
    private val UHD_HINT = tokenRegex("4[KК]|UHD")
    private val HDR = tokenRegex("HDR(?:10(?:\\+|Plus)?)?")
    private val DOLBY_VISION = tokenRegex("Dolby[ ._-]?Vision|DoVi")

    // Только в верхнем регистре, чтобы не путать с обычными словами.
    private val DV_SHORT = tokenRegex("DV", ignoreCase = false)

    fun parse(title: String): ParsedQuality {
        // Явное разрешение важнее пометки UHD («UHD BDRip 1080p» — это 1080p).
        val quality = when {
            P2160.containsMatchIn(title) -> VideoQuality.UHD_4K
            P1080.containsMatchIn(title) -> VideoQuality.FULL_HD
            P720.containsMatchIn(title) -> VideoQuality.HD
            UHD_HINT.containsMatchIn(title) -> VideoQuality.UHD_4K
            else -> VideoQuality.OTHER
        }
        return ParsedQuality(
            quality = quality,
            hdr = HDR.containsMatchIn(title),
            dolbyVision = DOLBY_VISION.containsMatchIn(title) || DV_SHORT.containsMatchIn(title),
        )
    }
}
