package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Разбор ответов публичных агрегаторов (JSON jacred и HTML открытых поисковиков). */
object BuiltinTorrentParser {

    fun parseJson(body: String, json: Json, type: MediaType): List<TorznabItem> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> root.values.firstOrNull { it is JsonArray } as? JsonArray ?: return emptyList()
            else -> return emptyList()
        }
        return array.mapNotNull { it as? JsonObject }
            .mapNotNull { obj -> toItem(obj, type) }
            .distinctBy { it.dedupeKey }
    }

    private fun toItem(obj: JsonObject, type: MediaType): TorznabItem? {
        val title = obj.str("title", "title2", "name", "originalname")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val magnet = obj.str("magnet", "magnetUrl", "magnet_url", "link")
            ?.takeIf { it.startsWith("magnet:", ignoreCase = true) }
        val url = obj.str("url", "link", "details")
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
        val infoHash = obj.str("infohash", "infoHash", "hash")?.trim()
        if (magnet == null && url == null && infoHash.isNullOrBlank()) return null
        val size = obj.str("sizeName")?.let(::parseSizeText)
            ?: obj.str("size")?.let(::parseSizeValue)
        return TorznabItem(
            title = title.trim(),
            link = url,
            magnetUrl = magnet,
            infoHash = infoHash,
            sizeBytes = size,
            seeders = obj.str("sid", "seeders", "seeds")?.toIntOrNull(),
            categories = listOf(if (type == MediaType.MOVIE) 2000 else 5000),
        )
    }

    fun parseHtml(body: String, type: MediaType): List<TorznabItem> {
        val items = mutableListOf<TorznabItem>()
        val rows = ROW.findAll(body).map { it.value }.toList().ifEmpty { listOf(body) }
        rows.forEach { row ->
            val magnet = MAGNET.find(row)?.value?.let(::unescapeHtml) ?: return@forEach
            val title = extractTitle(row, magnet) ?: return@forEach
            val size = SIZE.find(stripTags(row))?.value?.let(::parseSizeText)
            items += TorznabItem(
                title = title,
                magnetUrl = magnet,
                infoHash = INFO_HASH.find(magnet)?.groupValues?.get(1),
                sizeBytes = size,
                seeders = SEEDERS.find(row)?.groupValues?.get(1)?.toIntOrNull(),
                categories = listOf(if (type == MediaType.MOVIE) 2000 else 5000),
            )
        }
        return items.distinctBy { it.dedupeKey }
    }

    private fun extractTitle(row: String, magnet: String): String? {
        val anchors = ANCHOR.findAll(row).map { match ->
            val href = match.groupValues[1]
            val text = stripTags(match.groupValues[2]).trim()
            href to text
        }.toList()
        // 1) Ссылка на страницу раздачи — самый надёжный источник названия.
        anchors.firstOrNull { (href, text) -> text.length >= 6 && isTopicHref(href) }
            ?.second?.let { return it }
        // 2) Иначе — самая длинная не-magnet ссылка с осмысленным текстом.
        anchors.filter { (href, text) -> !href.startsWith("magnet:", true) && text.length >= 6 }
            .maxByOrNull { (_, text) -> text.length }
            ?.second?.let { return it }
        // 3) Последний шанс — dn из magnet; домены вида «rutor.info» отбрасываем.
        val dn = DN.find(magnet)?.groupValues?.get(1)?.let(::unescapeHtml)?.trim()
        return dn?.takeUnless { it.contains('.') && !it.contains(' ') }
    }

    /** Ссылки, ведущие на страницу раздачи (у разных трекеров — свой формат). */
    private fun isTopicHref(href: String): Boolean {
        val value = href.lowercase()
        return value.contains("viewtopic") || value.contains("/topic") ||
            value.contains("/torrent") || value.contains("view") || value.contains("t=")
    }

    private fun JsonObject.str(vararg keys: String): String? {
        keys.forEach { key ->
            val primitive = this[key] as? JsonPrimitive ?: return@forEach
            if (primitive.contentOrNull == null) return@forEach
            val value = if (primitive.isString) primitive.content else primitive.contentOrNull
            if (!value.isNullOrBlank()) return value.trim()
        }
        return null
    }

    private fun parseSizeValue(raw: String): Long? {
        raw.toLongOrNull()?.let { value ->
            return if (value >= 100_000L) value else value * 1024L * 1024L
        }
        return parseSizeText(raw)
    }

    private fun parseSizeText(raw: String): Long? {
        val match = SIZE_PARTS.find(raw) ?: return null
        val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].uppercase()) {
            "TB", "ТБ" -> 1024.0 * 1024 * 1024 * 1024
            "GB", "ГБ" -> 1024.0 * 1024 * 1024
            "MB", "МБ" -> 1024.0 * 1024
            "KB", "КБ" -> 1024.0
            else -> 1.0
        }
        return (number * multiplier).toLong()
    }

    private fun stripTags(value: String): String =
        unescapeHtml(value.replace(TAGS, " ")).replace(WHITESPACE, " ").trim()

    private fun unescapeHtml(value: String): String = value
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")

    private val ROW = Regex("<tr[^>]*>.*?</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val MAGNET = Regex("magnet:\\?[^\"'\\s<>]+", RegexOption.IGNORE_CASE)
    private val ANCHOR = Regex(
        "<a[^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val INFO_HASH = Regex("xt=urn:btih:([A-Fa-f0-9]{40}|[A-Za-z2-7]{32})", RegexOption.IGNORE_CASE)
    private val DN = Regex("[?&]dn=([^&]+)", RegexOption.IGNORE_CASE)
    private val SEEDERS = Regex("alt=\"S\"\\s*/?>\\s*&nbsp;\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val SIZE = Regex("\\d+(?:[.,]\\d+)?\\s*(?:TB|GB|MB|KB|ТБ|ГБ|МБ|КБ)", RegexOption.IGNORE_CASE)
    private val SIZE_PARTS = Regex("(\\d+(?:[.,]\\d+)?)\\s*(TB|GB|MB|KB|ТБ|ГБ|МБ|КБ|B)", RegexOption.IGNORE_CASE)
    private val TAGS = Regex("<[^>]+>")
    private val WHITESPACE = Regex("\\s+")
}
