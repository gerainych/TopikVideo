package com.topikvideo.app.ui.details

import androidx.compose.ui.graphics.Color

/**
 * Ожидаемая скорость и стабильность потока раздачи.
 * Тонкая цветная полоска сверху карточки; без анимаций, чтобы не тормозить прокрутку.
 */
enum class SpeedTier(val color: Color) {
    FAST(Color(0xFF4CAF50)),
    MEDIUM(Color(0xFFFFC107)),
    SLOW(Color(0xFFF44336)),
    DEAD(Color(0xFF9E9E9E)),
}

/** Оценка раздачи по количеству сидов и весу файла. */
object ReleaseSpeed {

    /** «Лёгкий» файл — до 5 ГБ: ему достаточно меньшего числа сидов для быстрого старта. */
    private const val LIGHT_FILE_BYTES = 5L * 1024 * 1024 * 1024

    fun tier(seeders: Int, sizeBytes: Long?): SpeedTier = when {
        seeders >= 15 -> SpeedTier.FAST
        seeders >= 8 && sizeBytes != null && sizeBytes < LIGHT_FILE_BYTES -> SpeedTier.FAST
        seeders >= 5 -> SpeedTier.MEDIUM
        seeders >= 1 -> SpeedTier.SLOW
        else -> SpeedTier.DEAD
    }
}
