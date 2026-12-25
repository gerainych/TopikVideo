package com.topikvideo.app.data

import kotlin.coroutines.cancellation.CancellationException

/** Ошибки слоя данных с понятными пользователю сообщениями. */
sealed class DataError(message: String) : Exception(message) {
    class TmdbKeyMissing : DataError("Укажите API-ключ TMDB в настройках")
    class TmdbError(details: String) : DataError("Ошибка TMDB: $details")
    class TorznabNotConfigured : DataError("Укажите адрес Torznab в настройках")
    class Torznab(details: String) : DataError("Ошибка поиска: $details")
    class InvalidMagnet : DataError("Некорректная magnet-ссылка")
    class ExternalTorrServerUnavailable(url: String) : DataError(
        "TorrServer не отвечает на ${url.hostPort()}. Запустите TorrServer или измените адрес в настройках",
    )
    class ExternalTorrServer(details: String) : DataError("TorrServer: $details")
}

/** «http://192.168.1.5:8091» → «192.168.1.5:8091». */
private fun String.hostPort(): String = removePrefix("http://").removePrefix("https://").trimEnd('/')

/** [runCatching], не перехватывающий отмену корутины. */
inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    Result.failure(error)
}
