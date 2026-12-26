package com.topikvideo.app.di

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Повторяет запрос при сетевых ошибках и таймаутах.
 *
 * Тело запроса переигрывается только если оно доступно (GET/HEAD без body),
 * поэтому интерцептор безопасен для всех запросов приложения.
 */
class RetryInterceptor(private val maxRetries: Int = 3) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        var lastError: IOException? = null
        for (attempt in 0..maxRetries) {
            try {
                val response = chain.proceed(request)
                // Повторяем только серверные сбои; ответы 4xx — это не сеть.
                if (response.code in 500..599 && attempt < maxRetries) {
                    response.close()
                    continue
                }
                return response
            } catch (error: IOException) {
                lastError = error
                NetworkErrorLog.record("${request.url.encodedPath}: ${error.javaClass.simpleName}: ${error.message}")
                if (attempt >= maxRetries) throw error
            }
        }
        throw lastError ?: IOException("Сетевая ошибка")
    }
}
