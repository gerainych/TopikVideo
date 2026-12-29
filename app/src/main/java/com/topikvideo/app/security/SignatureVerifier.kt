package com.topikvideo.app.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.Log
import com.topikvideo.app.BuildConfig
import java.security.MessageDigest

/**
 * Anti-Tamper: сверяет SHA-256 отпечаток сертификата установленного пакета
 * с отпечатком релизной подписи, вшитым в [BuildConfig.RELEASE_CERT_SHA256].
 *
 * Если APK был кем-то модифицирован и переподписан — отпечаток не совпадёт,
 * и приложение немедленно завершает работу. Проверка работает только в release.
 */
object SignatureVerifier {

    private const val TAG = "SignatureVerifier"

    /** Проверяет целостность подписи; при несовпадении завершает процесс. */
    fun enforce(context: Context) {
        // В debug-сборке подпись отладочная — проверку не выполняем.
        if (BuildConfig.DEBUG) return

        val expected = BuildConfig.RELEASE_CERT_SHA256.normalize()
        if (expected.isEmpty()) return

        val actual = currentSignatureSha256(context)
        if (actual == null || actual != expected) {
            Log.e(TAG, "Подпись не совпадает: ожидалось $expected, получено $actual")
            terminate()
        }
    }

    /** SHA-256 (hex, нижний регистр) от сертификата подписи текущего пакета. */
    private fun currentSignatureSha256(context: Context): String? = try {
        val pm = context.packageManager
        val packageName = context.packageName
        val certificate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val signers = when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
            signers?.firstOrNull()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()
        }
        certificate?.let { sha256(it.toByteArray()) }
    } catch (error: Throwable) {
        Log.e(TAG, "Не удалось прочитать подпись пакета", error)
        null
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun terminate() {
        // Жёстко завершаем процесс, чтобы модифицированная сборка не работала.
        Process.killProcess(Process.myPid())
        Runtime.getRuntime().exit(1)
    }
}

/** Приводит отпечаток к виду "hex в нижнем регистре без разделителей". */
private fun String.normalize(): String =
    lowercase().replace(":", "").replace(" ", "").trim()
