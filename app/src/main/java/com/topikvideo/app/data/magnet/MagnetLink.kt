package com.topikvideo.app.data.magnet

import java.net.URLDecoder

/** Разобранная magnet-ссылка. */
data class MagnetLink(val uri: String, val displayName: String?) {

    companion object {
        private const val PREFIX = "magnet:?"

        /** btih: 40 hex или 32 base32; btmh (BitTorrent v2): multihash SHA-256. */
        private val TOPIC = Regex(
            "urn:(?:btih:(?:[0-9a-f]{40}|[a-z2-7]{32})|btmh:1220[0-9a-f]{64})",
            RegexOption.IGNORE_CASE,
        )

        fun isMagnet(input: String): Boolean = input.trimStart().startsWith("magnet:", ignoreCase = true)

        /** @return null, если ссылка не содержит корректного идентификатора торрента. */
        fun parse(input: String): MagnetLink? {
            // Пробелы и переносы строк часто попадают в ссылку при вставке.
            val uri = input.trim().replace("\r", "").replace("\n", "").replace(" ", "%20")
            if (!uri.startsWith(PREFIX, ignoreCase = true)) return null

            val params = uri.substring(PREFIX.length).split('&').map { part ->
                part.substringBefore('=').lowercase() to decode(part.substringAfter('=', ""))
            }
            val hasTopic = params.any { (key, value) -> key.startsWith("xt") && TOPIC.matches(value) }
            if (!hasTopic) return null

            val name = params.firstOrNull { it.first == "dn" }?.second?.takeIf { it.isNotBlank() }
            return MagnetLink(uri, name)
        }

        private fun decode(value: String): String =
            runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
    }
}
