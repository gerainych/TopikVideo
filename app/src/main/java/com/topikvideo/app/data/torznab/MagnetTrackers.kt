package com.topikvideo.app.data.torznab

/**
 * Подмешивает публичные announce-трекеры в magnet-ссылку раздачи, чтобы загрузка
 * стартовала быстрее и не зависела только от DHT (TorrServer и встроенный libtorrent4j).
 */
object MagnetTrackers {

    /** Собирает magnet-ссылку из info-hash и названия. */
    fun baseMagnet(infoHash: String, name: String?): String {
        val dn = name?.takeIf { it.isNotBlank() }?.let { "&dn=${it.encodeParam()}" }.orEmpty()
        return "magnet:?xt=urn:btih:$infoHash$dn"
    }

    /** Возвращает копию раздачи с дополненной magnet-ссылкой (без дублей трекеров). */
    fun enrich(item: TorznabItem, trackers: List<String>): TorznabItem {
        val magnet = item.magnetUrl?.takeIf { it.startsWith("magnet:", ignoreCase = true) }
            ?: item.infoHash?.takeIf { it.isNotBlank() }?.let { baseMagnet(it, item.title) }
            ?: return item
        if (trackers.isEmpty()) return item.copy(magnetUrl = magnet)

        val existing = existingTrackers(magnet)
        val additions = trackers.filterNot { it in existing }
        if (additions.isEmpty()) return item.copy(magnetUrl = magnet)

        val suffix = additions.joinToString("") { "&tr=${it.encodeParam()}" }
        return item.copy(magnetUrl = magnet + suffix)
    }

    private fun existingTrackers(magnet: String): Set<String> =
        TRACKER.findAll(magnet).mapNotNull { it.groupValues[1].decodeParam() }.toSet()

    private val TRACKER = Regex("[?&]tr=([^&]+)", RegexOption.IGNORE_CASE)
}
