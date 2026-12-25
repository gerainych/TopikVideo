package com.topikvideo.app.di

import android.content.Context
import coil.ImageLoader
import coil.memory.MemoryCache
import com.topikvideo.app.data.settings.InterfaceMode

/** Загрузчик Coil под режим интерфейса поверх общего OkHttpClient. */
object ImageLoaderFactory {

    private const val PERFORMANCE_CACHE_PERCENT = 0.15

    fun create(context: Context, mode: InterfaceMode): ImageLoader {
        val builder = ImageLoader.Builder(context).okHttpClient { NetworkModule.okHttpClient }
        if (mode == InterfaceMode.PERFORMANCE) {
            builder
                .memoryCache {
                    MemoryCache.Builder(context).maxSizePercent(PERFORMANCE_CACHE_PERCENT).build()
                }
                .allowRgb565(true)
                .crossfade(false)
        } else {
            builder.crossfade(true)
        }
        return builder.build()
    }
}
