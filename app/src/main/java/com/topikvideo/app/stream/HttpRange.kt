package com.topikvideo.app.stream

/** Разобранный HTTP Range: включительный интервал [start, endInclusive]. */
internal data class ByteRange(val start: Long, val endInclusive: Long) {
    val length: Long get() = endInclusive - start + 1L
}

/**
 * Разбор заголовка `Range` (RFC 7233, только единичный диапазон `bytes=`).
 *
 * Поддерживаются формы: `bytes=0-`, `bytes=100-199`, `bytes=-500` (последние 500 байт).
 * Несколько диапазонов в одном заголовке не поддерживаются — обслуживается только первый.
 */
internal object HttpRangeParser {

    sealed interface Result {
        /** Заголовка нет или он не про байты — отдаём весь контент (200 OK). */
        data object Full : Result

        /** Валидный диапазон — отдаём 206 Partial Content. */
        data class Partial(val range: ByteRange) : Result

        /** Диапазон вне границ контента — отдаём 416 Range Not Satisfiable. */
        data object Unsatisfiable : Result
    }

    private const val PREFIX = "bytes="

    fun parse(header: String?, totalLength: Long): Result {
        if (header.isNullOrBlank()) return Result.Full
        val spec = header.trim()
        if (!spec.startsWith(PREFIX, ignoreCase = true)) return Result.Full
        if (totalLength <= 0L) return Result.Unsatisfiable

        // Мультидиапазоны не поддерживаем: берём первую часть до запятой.
        val first = spec.substring(PREFIX.length).substringBefore(',').trim()
        val dash = first.indexOf('-')
        if (dash < 0) return Result.Unsatisfiable

        val startPart = first.substring(0, dash).trim()
        val endPart = first.substring(dash + 1).trim()

        val range = when {
            startPart.isEmpty() -> parseSuffix(endPart, totalLength)
            else -> parseFromStart(startPart, endPart, totalLength)
        } ?: return Result.Unsatisfiable

        if (range.start < 0L || range.endInclusive >= totalLength || range.start > range.endInclusive) {
            return Result.Unsatisfiable
        }
        return Result.Partial(range)
    }

    /** `-N` — последние N байт файла. */
    private fun parseSuffix(endPart: String, totalLength: Long): ByteRange? {
        val suffix = endPart.toLongOrNull() ?: return null
        if (suffix <= 0L) return null
        val start = (totalLength - suffix).coerceAtLeast(0L)
        return ByteRange(start, totalLength - 1L)
    }

    /** `start-` или `start-end`. */
    private fun parseFromStart(startPart: String, endPart: String, totalLength: Long): ByteRange? {
        val start = startPart.toLongOrNull() ?: return null
        if (start < 0L || start >= totalLength) return null
        val end = if (endPart.isEmpty()) {
            totalLength - 1L
        } else {
            val parsedEnd = endPart.toLongOrNull() ?: return null
            if (parsedEnd < start) return null
            parsedEnd.coerceAtMost(totalLength - 1L)
        }
        return ByteRange(start, end)
    }
}
