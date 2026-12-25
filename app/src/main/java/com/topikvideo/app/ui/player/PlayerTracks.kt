package com.topikvideo.app.ui.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector

/** Одна выбираемая дорожка (аудио или субтитры) из контейнера MKV/MP4. */
data class TrackOption(
    val group: Tracks.Group,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean,
)

object PlayerTracks {

    fun audio(player: ExoPlayer): List<TrackOption> = collect(player, C.TRACK_TYPE_AUDIO)

    fun text(player: ExoPlayer): List<TrackOption> = collect(player, C.TRACK_TYPE_TEXT)

    fun subtitlesDisabled(player: ExoPlayer): Boolean =
        player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

    fun select(
        player: ExoPlayer,
        selector: DefaultTrackSelector,
        type: Int,
        option: TrackOption?,
    ) {
        val builder = selector.buildUponParameters()
        if (option == null) {
            builder.setTrackTypeDisabled(type, true)
        } else {
            builder.setTrackTypeDisabled(type, false)
            builder.clearOverridesOfType(type)
            builder.setOverrideForType(
                TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex),
            )
        }
        player.trackSelectionParameters = builder.build()
    }

    private fun collect(player: ExoPlayer, type: Int): List<TrackOption> {
        val result = mutableListOf<TrackOption>()
        var number = 0
        for (group in player.currentTracks.groups) {
            if (group.type != type) continue
            for (index in 0 until group.length) {
                number++
                result += TrackOption(
                    group = group,
                    trackIndex = index,
                    label = labelOf(group.getTrackFormat(index), number),
                    selected = group.isTrackSelected(index),
                )
            }
        }
        return result
    }

    private fun labelOf(format: Format, number: Int): String {
        val name = format.label?.takeIf { it.isNotBlank() }
            ?: format.language?.takeIf { it.isNotBlank() }
            ?: "Дорожка $number"
        val language = format.language?.takeIf { it.isNotBlank() && it != name }
        return if (language != null) "$name ($language)" else name
    }
}
