package com.topikvideo.app

import android.app.Application
import android.util.Log
import com.topikvideo.app.crash.CrashReporter
import com.topikvideo.app.di.AppGraph

/** Application-класс TopikVideo: ставит обработчик ошибок и собирает зависимости. */
class TopikVideoApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        try {
            AppGraph.init(this)
            AppGraph.startBackgroundServices()
        } catch (error: Throwable) {
            // Без перехвата приложение падало бы до первого экрана и не смогло бы показать ошибку.
            Log.e("TopikVideoApp", "Ошибка инициализации", error)
            CrashReporter.save(this, error)
        }
    }
}
