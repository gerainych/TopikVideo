package com.topikvideo.app.data.region

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Определяет страну пользователя по IP (для регионального выбора языка озвучки). */
object RegionDetector {

    private const val ENDPOINT = "https://ipwho.is/"
    private val COUNTRY_CODE = Regex("\"country_code\"\\s*:\\s*\"([A-Za-z]{2})\"")

    /** Код страны ISO 3166-1 alpha-2 (например «BY») или null, если определить не удалось. */
    suspend fun detectCountry(client: OkHttpClient): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(ENDPOINT)
                .header("User-Agent", "TopikVideo")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("ipwho.is HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                COUNTRY_CODE.find(body)?.groupValues?.get(1)?.uppercase()
            }
        }.getOrNull()
    }
}
