package com.topikvideo.app.data.torznab

import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Первое непустое значение по перечисленным ключам (строка или число). */
internal fun JsonObject.str(vararg keys: String): String? {
    keys.forEach { key ->
        val primitive = this[key] as? JsonPrimitive ?: return@forEach
        val value = primitive.contentOrNull
        if (!value.isNullOrBlank()) return value.trim()
    }
    return null
}

/** Только латинские буквы (англоязычные API не понимают кириллицу). */
internal fun String.isLatinLetter(): Boolean = any { it in 'a'..'z' || it in 'A'..'Z' }

/** Кодирование значения для query-параметра magnet-ссылки. */
internal fun String.encodeParam(): String =
    runCatching { URLEncoder.encode(this, "UTF-8").replace("+", "%20") }.getOrDefault(this)

internal fun String.decodeParam(): String =
    runCatching { URLDecoder.decode(this, "UTF-8") }.getOrDefault(this)
