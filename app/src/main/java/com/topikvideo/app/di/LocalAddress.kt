package com.topikvideo.app.di

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Определяет, указывает ли адрес на локальную сеть/устройство.
 * Для таких адресов используется [NetworkModule.localOkHttpClient]: только HTTP/1.1,
 * без автоматического повтора и без заголовка `Expect: 100-continue`.
 */
object LocalAddress {

    fun isLocal(host: String?): Boolean {
        val h = host?.trim()?.lowercase()?.trim('[', ']')?.takeIf { it.isNotEmpty() } ?: return false
        if (h == "localhost" || h == "::1" || h == "0.0.0.0") return true
        if (h.startsWith("127.")) return true
        if (h.startsWith("192.168.")) return true
        if (h.startsWith("10.")) return true
        // Приватный диапазон 172.16.0.0 – 172.31.255.255.
        if (h.startsWith("172.")) {
            val second = h.substringAfter('.').substringBefore('.').toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        return false
    }

    /** Проверка по строке URL вида «http://127.0.0.1:8091». */
    fun isLocalUrl(url: String?): Boolean {
        val raw = url?.trim()?.trimEnd('/') ?: return false
        if (raw.isEmpty()) return false
        val parsed = raw.toHttpUrlOrNull() ?: return false
        return isLocal(parsed.host)
    }
}
