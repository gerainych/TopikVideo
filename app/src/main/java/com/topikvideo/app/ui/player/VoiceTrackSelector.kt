package com.topikvideo.app.ui.player

import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector

/** Автоматический выбор аудиодорожки по выбранному языку озвучки в ExoPlayer. */
object VoiceTrackSelector {

    /** Выбирает дорожку, совпадающую с [langCode] (ISO 639-1), если она есть в файле. */
    fun pick(player: ExoPlayer, selector: DefaultTrackSelector, langCode: String) {
        val target = codesFor(langCode)
        val match = PlayerTracks.audio(player).firstOrNull { option ->
            val language = languageOf(option.group, option.trackIndex)?.lowercase()
            language != null && target.any { language.startsWith(it) }
        } ?: return
        PlayerTracks.select(player, selector, C.TRACK_TYPE_AUDIO, match)
    }

    private fun languageOf(group: Tracks.Group, trackIndex: Int): String? =
        group.getTrackFormat(trackIndex).language?.takeIf { it.isNotBlank() }

    private fun codesFor(code: String): List<String> = when (code) {
        "ru" -> listOf("ru", "rus")
        "uk" -> listOf("uk", "ukr")
        "be" -> listOf("be", "bel")
        "en" -> listOf("en", "eng")
        else -> listOf(code)
    }
}
