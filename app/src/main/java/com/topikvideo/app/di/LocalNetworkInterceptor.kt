package com.topikvideo.app.di

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Для локальных запросов (TorrServer и т.п.) убирает заголовок `Expect: 100-continue`.
 *
 * Android 10 (API 29) + TorrServer сбрасывает соединение при ожидании 100-continue
 * (StreamResetException / PROTOCOL_ERROR), поэтому POST /torrents с magnet-ссылкой
 * должен уходить сразу с телом.
 */
class LocalNetworkInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header("Expect") == null) return chain.proceed(request)

        val cleaned = request.newBuilder().removeHeader("Expect").build()
        return chain.proceed(cleaned)
    }
}
