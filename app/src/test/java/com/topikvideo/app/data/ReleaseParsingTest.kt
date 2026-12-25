package com.topikvideo.app.data

import com.topikvideo.app.data.magnet.MagnetLink
import com.topikvideo.app.data.release.EpisodeParser
import com.topikvideo.app.data.release.QualityParser
import com.topikvideo.app.data.release.ReleaseFilter
import com.topikvideo.app.data.release.ReleaseMatcher
import com.topikvideo.app.data.release.ReleaseRequest
import com.topikvideo.app.data.release.VoiceoverParser
import com.topikvideo.app.data.torznab.TorznabItem
import com.topikvideo.app.data.torznab.TorznabXmlParser
import com.topikvideo.app.domain.model.VideoQuality
import com.topikvideo.app.domain.model.Voiceover
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseParsingTest {

    @Test
    fun quality() {
        val uhd = QualityParser.parse("Dune 2021 2160p UHD BDRemux HDR10+ DV")
        assertEquals(VideoQuality.UHD_4K, uhd.quality)
        assertTrue(uhd.hdr && uhd.dolbyVision)
        assertEquals(VideoQuality.FULL_HD, QualityParser.parse("Дюна UHD BDRip 1080p").quality)
        assertEquals(VideoQuality.HD, QualityParser.parse("Дюна_720p_WEB-DL").quality)
        assertFalse(QualityParser.parse("Дюна HDRip HDRezka").hdr)
    }

    @Test
    fun voiceovers() {
        assertEquals(setOf(Voiceover.DUB), VoiceoverParser.parse("Дюна (2021) WEB-DL 1080p | Дубляж"))
        assertEquals(setOf(Voiceover.LOSTFILM), VoiceoverParser.parse("Сериал / Show [MVO LostFilm]"))
        assertEquals(setOf(Voiceover.DUB, Voiceover.MULTI), VoiceoverParser.parse("Дюна 1080p | D, P"))
        assertEquals(setOf(Voiceover.KUBIK), VoiceoverParser.parse("Шоу | Кубик в Кубе"))
        assertEquals(setOf(Voiceover.ORIGINAL), VoiceoverParser.parse("Dune.2021.1080p.WEB-DL"))
    }

    @Test
    fun episodes() {
        assertEquals(1..1, EpisodeParser.parse("Show S01E01-08 1080p").seasons)
        assertEquals(1..8, EpisodeParser.parse("Show S01E01-08 1080p").episodes)
        val russian = EpisodeParser.parse("Шоу (2 сезон: 1-10 серии из 10)")
        assertEquals(2..2, russian.seasons)
        assertEquals(1..10, russian.episodes)
        val listed = EpisodeParser.parse("Шоу / Сезон: 3 / Серии: 1-6 из 8")
        assertEquals(3..3, listed.seasons)
        assertEquals(1..6, listed.episodes)
    }

    @Test
    fun matching() {
        val movie = ReleaseRequest(listOf("Дюна", "Dune"), 2021, isShow = false)
        assertTrue(ReleaseMatcher.matches("Дюна / Dune (2021) 1080p", movie))
        assertFalse(ReleaseMatcher.matches("Дюна: Часть вторая / Dune: Part Two (2024)", movie))
        val show = ReleaseRequest(listOf("Шоу"), 2020, isShow = true, season = 2, episode = 3, totalSeasons = 3)
        assertTrue(ReleaseMatcher.matches("Шоу / Сезон 2", show))
        assertFalse(ReleaseMatcher.matches("Шоу / Сезон 1", show))
    }

    @Test
    fun nonVideoIsDropped() {
        assertFalse(ReleaseFilter.isLikelyVideo(TorznabItem("Dune OST (2021) FLAC")))
        assertFalse(ReleaseFilter.isLikelyVideo(TorznabItem("Дюна FB2")))
        assertTrue(ReleaseFilter.isLikelyVideo(TorznabItem("Dune 2021 BDRip XviD MP3")))
    }

    @Test
    fun torznabXml() {
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
            <rss xmlns:torznab="http://torznab.com/schemas/2015/feed"><channel><title>x</title>
            <item><title>Dune 1080p</title><size>2000000000</size>
            <torznab:attr name="seeders" value="12"/>
            <torznab:attr name="magneturl" value="magnet:?xt=urn:btih:abc"/></item>
            </channel></rss>"""
        val item = TorznabXmlParser.parse(xml.byteInputStream()).single()
        assertEquals("Dune 1080p", item.title)
        assertEquals(12, item.seeders)
        assertEquals("magnet:?xt=urn:btih:abc", item.magnetUrl)
    }

    @Test
    fun magnet() {
        val hash = "0123456789abcdef0123456789abcdef01234567"
        assertEquals("My Film", MagnetLink.parse(" magnet:?xt=urn:btih:$hash&dn=My+Film\n")?.displayName)
        assertNull(MagnetLink.parse("magnet:?dn=nohash"))
        assertNull(MagnetLink.parse("https://example.com"))
    }
}
