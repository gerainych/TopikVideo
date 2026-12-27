package com.topikvideo.app.data.playback

import com.topikvideo.app.di.LocalAddress
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Проверяет, отдаёт ли торрент-сервер (встроенный или TorrServer) настоящий видеопоток,
 * до запуска плеера. Отсекает HTML-страницы, JSON и пустые ответы, из-за которых
 * ExoPlayer падал с UnrecognizedInputFormatException.
 */
class StreamAvailabilityProbe(
    private val httpClient: OkHttpClient,
    private val localHttpClient: OkHttpClient = httpClient,
) {

    /** true — сервер ответил содержимым, похожим на видео; иначе поток недоступен. */
    suspend fun isVideoStream(url: String): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-4095")
            .get()
            .build()
        try {
            clientFor(url).newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext false
                val type = response.body?.contentType()?.toString().orEmpty().lowercase()
                if (type.contains("text/html") || type.contains("application/json")) {
                    return@withContext false
                }
                val bytes = response.body?.bytes() ?: return@withContext false
                if (bytes.isEmpty()) return@withContext false
                type.startsWith("video/") || type.contains("octet-stream") || looksLikeVideo(bytes)
            }
        } catch (error: IOException) {
            false
        }
    }

    /** Распознаёт распространённые контейнеры по «магическим» байтам. */
    private fun looksLikeVideo(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b = bytes
        return (b[0] == 'f'.code.toByte() && b[1] == 't'.code.toByte()) ||
            (b[0] == 0x1A.toByte() && b[1] == 0x45.toByte() && b[2] == 0xDF.toByte() && b[3] == 0xA3.toByte()) ||
            b[0] == 0x47.toByte() ||
            (b[0] == 'R'.code.toByte() && b[1] == 'I'.code.toByte() &&
                b[2] == 'F'.code.toByte() && b[3] == 'F'.code.toByte())
    }

    private fun clientFor(url: String): OkHttpClient =
        if (LocalAddress.isLocalUrl(url)) localHttpClient else httpClient
}
