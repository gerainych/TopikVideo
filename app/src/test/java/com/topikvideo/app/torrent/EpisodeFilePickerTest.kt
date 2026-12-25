package com.topikvideo.app.torrent

import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.torrent.EpisodeFilePicker.VideoFile
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeFilePickerTest {

    @Test
    fun picksRequestedEpisodeFromSeasonPack() {
        val files = listOf(
            VideoFile(0, "Show/Show.S02E01.mkv", 900),
            VideoFile(1, "Show/Show.S02E02.mkv", 800),
        )
        assertEquals(1, EpisodeFilePicker.pick(files, EpisodeRef(2, 2)))
    }

    @Test
    fun understandsPlainNumberedFiles() {
        val files = listOf(VideoFile(0, "01. Start.mkv", 900), VideoFile(1, "02. Next.mkv", 800))
        assertEquals(1, EpisodeFilePicker.pick(files, EpisodeRef(1, 2)))
    }

    @Test
    fun fallsBackToLargestFile() {
        val files = listOf(VideoFile(3, "sample.mkv", 10), VideoFile(4, "movie.mkv", 900))
        assertEquals(4, EpisodeFilePicker.pick(files, null))
    }
}
