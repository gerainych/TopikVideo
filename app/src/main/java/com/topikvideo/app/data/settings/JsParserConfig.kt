package com.topikvideo.app.data.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Подключённый внешний JS-парсер онлайн-источников (.m3u8 / .mp4). */
@Serializable
data class JsParserConfig(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
)

/** Сериализация списка JS-парсеров в строку DataStore. */
object JsParsersCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(list: List<JsParserConfig>): String =
        runCatching { json.encodeToString(list) }.getOrDefault("")

    fun decode(raw: String?): List<JsParserConfig> = raw
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { json.decodeFromString<List<JsParserConfig>>(it) }.getOrNull() }
        .orEmpty()
}
