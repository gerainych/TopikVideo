package com.topikvideo.app.ui.voice

/** Распознанная голосовая команда перемотки. */
sealed interface VoiceCommand {

    /** Перейти к абсолютной позиции. */
    data class SeekTo(val positionMs: Long) : VoiceCommand

    /** Сдвинуть воспроизведение на [deltaMs] (может быть отрицательным). */
    data class SeekBy(val deltaMs: Long) : VoiceCommand

    companion object {

        /** Понимает русские команды: «на 1 час 20 минут», «вперёд на 5 минут», «назад на 30 секунд», «в начало». */
        fun parse(raw: String): VoiceCommand? {
            val text = raw.lowercase()
            if (text.contains("в начало") || text.contains("с начала") || text.contains("сначал")) {
                return SeekTo(0L)
            }
            val total = durationMs(text) ?: return null
            if (total <= 0L) return null
            return when {
                text.contains("назад") -> SeekBy(-total)
                text.contains("вперёд") || text.contains("вперед") ||
                    text.contains("дальше") || text.contains("потом") -> SeekBy(total)
                else -> SeekTo(total)
            }
        }

        private val HOUR = Regex("(\\d+)\\s*(?:ч\\b|час)")
        private val MINUTE = Regex("(\\d+)\\s*(?:м\\b|мин)")
        private val SECOND = Regex("(\\d+)\\s*(?:с\\b|сек)")

        /** Суммарная длительность, упомянутая в команде, в миллисекундах. */
        private fun durationMs(text: String): Long? {
            var found = false
            val hours = HOUR.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val minutes = MINUTE.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val seconds = SECOND.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            if (HOUR.containsMatchIn(text) || MINUTE.containsMatchIn(text) || SECOND.containsMatchIn(text)) {
                found = true
            }
            if (!found) {
                // «на 45» без единицы — считаем минуты (частый сценарий «на 45 минуту»).
                val bare = Regex("(\\d+)").find(text)?.groupValues?.get(1)?.toLongOrNull() ?: return null
                return bare * 60_000L
            }
            return (hours * 3600L + minutes * 60L + seconds) * 1000L
        }
    }
}
