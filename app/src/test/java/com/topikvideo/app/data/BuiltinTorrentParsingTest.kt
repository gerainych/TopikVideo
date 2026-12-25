package com.topikvideo.app.data

import com.topikvideo.app.data.magnet.MagnetLink
import com.topikvideo.app.data.torznab.BuiltinTorrentParser
import com.topikvideo.app.data.torznab.MagnetTrackers
import com.topikvideo.app.data.torznab.TorznabItem
import com.topikvideo.app.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltinTorrentParsingTest {

    @Test
    fun rutorRowGivesTitleSeedersAndHash() {
        val html = """
            <table>
            <tr class="gai"><td>15&nbsp;Июл&nbsp;26</td><td ><a class="downgif" href="//d.rutor.info/download/1099010"><img src="//cdnbunny.org/i/d.gif" alt="D" /></a><a href="magnet:?xt=urn:btih:c443e26ed37c452cd1edadfbd72b085f5118c93f&dn=rutor.info&tr=udp://opentor.net:6969"><img src="//cdnbunny.org/i/m.png" alt="M" /></a>
            <a href="/torrent/1099010/planeta-djuna_planet-dune-2021-web-dl-1080p-p">Планета Дюна / Planet Dune (2021) WEB-DL 1080p | P </a></td> <td align="right">3<img src="//cdnbunny.org/i/com.gif" alt="C" /></td>
            <td align="right">2.54&nbsp;GB</td><td align="center"><span class="green"><img src="//cdnbunny.org/t/arrowup.gif" alt="S" />&nbsp;11</span>&nbsp;<img src="//cdnbunny.org/t/arrowdown.gif" alt="L" /><span class="red">&nbsp;0</span></td></tr>
            </table>
        """.trimIndent()

        val item = BuiltinTorrentParser.parseHtml(html, MediaType.MOVIE).single()
        assertEquals("Планета Дюна / Planet Dune (2021) WEB-DL 1080p | P", item.title)
        assertEquals(11, item.seeders)
        assertEquals("c443e26ed37c452cd1edadfbd72b085f5118c93f", item.infoHash)
        assertTrue(item.magnetUrl!!.startsWith("magnet:?"))
    }

    @Test
    fun trackersAreMixedIntoMagnetOnce() {
        val hash = "0123456789abcdef0123456789abcdef01234567"
        val item = TorznabItem(
            title = "Dune 2021 1080p",
            magnetUrl = MagnetTrackers.baseMagnet(hash, "Dune 2021 1080p"),
            infoHash = hash,
        )
        val tracker = "udp://tracker.opentrackr.org:1337/announce"

        val enriched = MagnetTrackers.enrich(item, listOf(tracker))
        assertNotNull(MagnetLink.parse(enriched.magnetUrl!!))
        assertTrue(enriched.magnetUrl!!.contains("tr="))

        // Повторное подмешивание не должно дублировать трекер.
        val again = MagnetTrackers.enrich(enriched, listOf(tracker))
        assertEquals(enriched.magnetUrl, again.magnetUrl)
    }
}
