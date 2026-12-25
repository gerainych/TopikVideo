package com.topikvideo.app.di

import com.topikvideo.app.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

/**
 * Общие сетевые компоненты: JSON и единый обычный OkHttpClient.
 * DoH временно отключён, чтобы исключить сбои при старте и проверке.
 */
object NetworkModule {

    private val SECRET_PARAMS =
        Regex("(api_key|apikey|jackett_apikey|passkey)=[^&\\s]+", RegexOption.IGNORE_CASE)

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    private val loggingInterceptor: HttpLoggingInterceptor by lazy {
        // API-ключи передаются в query-параметрах и не должны попадать в logcat.
        val logger = HttpLoggingInterceptor.Logger { message ->
            HttpLoggingInterceptor.Logger.DEFAULT.log(message.replace(SECRET_PARAMS, "$1=***"))
        }
        HttpLoggingInterceptor(logger).apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(loggingInterceptor)
            .build()
    }
}
