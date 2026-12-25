package com.topikvideo.app.data.tmdb

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Создаёт Retrofit-клиент TMDB для сервера API из настроек.
 * При смене адреса сервера клиент пересобирается; сеть идёт через общий OkHttpClient с DoH.
 */
class TmdbClient(
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val apiServer: suspend () -> String,
) {

    @Volatile
    private var cached: CachedApi? = null

    suspend fun api(): TmdbApi {
        // Двойная нормализация: определяем реальный адрес API и гарантируем, что он
        // всегда заканчивается на «/3/» (иначе относительные пути @GET дадут 404).
        val baseUrl = TmdbEndpoints.normalizeApiBase(TmdbEndpoints.apiBase(apiServer()))
        cached?.takeIf { it.baseUrl == baseUrl }?.let { return it.api }
        synchronized(this) {
            cached?.takeIf { it.baseUrl == baseUrl }?.let { return it.api }
            val retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(httpClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
            val api = retrofit.create(TmdbApi::class.java)
            cached = CachedApi(baseUrl, api)
            return api
        }
    }

    private class CachedApi(val baseUrl: String, val api: TmdbApi)
}
