package com.topikvideo.app.data.torznab

/**
 * Итог комбинированного поиска: найденные раздачи и краткая диагностика по источникам,
 * которые ответили ошибкой или таймаутом (например, «Rutor: таймаут»).
 */
data class SearchOutcome(
    val items: List<TorznabItem>,
    val diagnostics: List<String> = emptyList(),
) {
    /** Понятная пользователю строка о проблемах источников; null, если их не было. */
    val notice: String?
        get() = diagnostics.takeIf { it.isNotEmpty() }?.joinToString("; ")
}
