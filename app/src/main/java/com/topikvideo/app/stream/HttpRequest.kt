package com.topikvideo.app.stream

import java.io.InputStream

/** Минимальное представление HTTP/1.1 запроса, достаточное для раздачи видео. */
internal data class HttpRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
) {
    fun header(name: String): String? = headers[name.lowercase()]
}

/** Читает стартовую строку и заголовки запроса. Тело запроса (для GET/HEAD) не читается. */
internal object HttpRequestReader {

    private const val MAX_LINE_LENGTH = 8192
    private const val MAX_HEADERS = 64

    /** Возвращает null, если соединение закрыто до получения данных. */
    fun read(input: InputStream): HttpRequest? {
        val requestLine = readLine(input) ?: return null
        val parts = requestLine.split(' ', limit = 3)
        if (parts.size < 2 || parts[0].isBlank()) return null

        val headers = LinkedHashMap<String, String>()
        var count = 0
        while (count < MAX_HEADERS) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0) {
                headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
            }
            count++
        }
        return HttpRequest(method = parts[0].uppercase(), path = parts[1], headers = headers)
    }

    /** Читает строку, завершённую LF (CR перед LF отбрасывается). */
    private fun readLine(input: InputStream): String? {
        val bytes = ArrayList<Byte>(128)
        while (true) {
            val value = input.read()
            if (value < 0) return if (bytes.isEmpty()) null else String(bytes.toByteArray(), Charsets.ISO_8859_1)
            if (value == '\n'.code) break
            if (bytes.size >= MAX_LINE_LENGTH) break
            bytes.add(value.toByte())
        }
        if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) {
            bytes.removeAt(bytes.size - 1)
        }
        return String(bytes.toByteArray(), Charsets.ISO_8859_1)
    }
}
