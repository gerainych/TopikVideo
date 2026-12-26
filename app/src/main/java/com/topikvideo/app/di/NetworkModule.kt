package com.topikvideo.app.di

import com.topikvideo.app.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Protocol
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
            // Принудительный HTTP/1.1: часть прошивок Android TV (Sony BRAVIA, Android 10)
            // сбрасывают HTTP/2-соединения TorrServer с PROTOCOL_ERROR.
            .protocols(listOf(Protocol.HTTP_1_1))
            // Принудительный IPv4-резолвер: на части Android TV IPv6 «висит» до таймаута.
            .dns(Ipv4Dns())
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            // callTimeout не задаём: он ограничивает и чтение тела (загрузку APK).
            .retryOnConnectionFailure(true)
            .addInterceptor(RetryInterceptor())
            .addInterceptor(loggingInterceptor)
            .build()
    }

    /**
     * Клиент для локальных адресов (127.0.0.1, localhost, 192.168.*.*, 10.*.*.*, 172.16-31.*.*).
     *
     * Отличия от [okHttpClient]:
     * - только HTTP/1.1;
     * - `retryOnConnectionFailure(false)` — локальный сервер не терпит повторную отправку тела;
     * - нет [RetryInterceptor], чтобы не переигрывать POST-запросы;
     * - [LocalNetworkInterceptor] убирает `Expect: 100-continue`.
     */
    val localOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .dns(Ipv4Dns())
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .addInterceptor(LocalNetworkInterceptor())
            .addInterceptor(loggingInterceptor)
            .build()
    }
}
