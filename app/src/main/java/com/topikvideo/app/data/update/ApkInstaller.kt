package com.topikvideo.app.data.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Скачивает APK обновления и запускает системный установщик через FileProvider. */
object ApkInstaller {

    /** Скачивает APK в кэш приложения и возвращает файл. */
    suspend fun download(client: OkHttpClient, context: Context, url: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val target = File(dir, "topikvideo-update.apk")
        if (target.exists()) target.delete()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TopikVideo")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Не удалось скачать APK (HTTP ${response.code})")
            val body = response.body ?: throw IOException("Пустой ответ при скачивании APK")
            body.byteStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        }
        target
    }

    /** Открывает системный установщик для скачанного [apk]. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
