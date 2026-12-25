package com.topikvideo.app.stream

import java.io.BufferedOutputStream
import java.io.InputStream

/** Формирование HTTP/1.1 ответов локального стриминг-сервера. */
internal class HttpResponseWriter(private val output: BufferedOutputStream) {

    /**
     * Ответ с телом (видео) или без него (HEAD).
     * [openBody] вызывается только если [sendBody] = true.
     */
    fun writeStreamResponse(
        status: String,
        mimeType: String,
        contentLength: Long,
        contentRange: String?,
        sendBody: Boolean,
        openBody: () -> InputStream,
    ) {
        val headers = buildString {
            append("HTTP/1.1 ").append(status).append(LINE_END)
            append("Content-Type: ").append(mimeType).append(LINE_END)
            append("Accept-Ranges: bytes").append(LINE_END)
            append("Content-Length: ").append(contentLength).append(LINE_END)
            if (contentRange != null) append("Content-Range: ").append(contentRange).append(LINE_END)
            append("Cache-Control: no-store").append(LINE_END)
            append("Connection: close").append(LINE_END)
            append(LINE_END)
        }
        output.write(headers.toByteArray(Charsets.ISO_8859_1))
        if (sendBody) {
            openBody().use { stream -> copy(stream) }
        }
        output.flush()
    }

    /** Короткий текстовый ответ (400/404/405/416/503 и т.п.). */
    fun writeSimple(code: Int, reason: String, extraHeader: String? = null) {
        val body = "$code $reason".toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 ").append(code).append(' ').append(reason).append(LINE_END)
            append("Content-Type: text/plain; charset=utf-8").append(LINE_END)
            append("Content-Length: ").append(body.size).append(LINE_END)
            if (extraHeader != null) append(extraHeader).append(LINE_END)
            append("Connection: close").append(LINE_END)
            append(LINE_END)
        }
        output.write(header.toByteArray(Charsets.ISO_8859_1))
        output.write(body)
        output.flush()
    }

    private fun copy(input: InputStream) {
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
        }
    }

    private companion object {
        const val COPY_BUFFER_SIZE = 64 * 1024
        const val LINE_END = "\r\n"
    }
}
