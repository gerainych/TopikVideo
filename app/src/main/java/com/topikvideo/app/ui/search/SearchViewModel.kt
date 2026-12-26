package com.topikvideo.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.MediaSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    /** null — поиск ещё не выполнялся. */
    val results: List<MediaSummary>? = null,
    /** Живые подсказки по вводу (debounce). null — подсказок нет. */
    val preview: List<MediaSummary>? = null,
    val error: String? = null,
)

class SearchViewModel : ViewModel() {

    private val history = AppGraph.historyRepository
    private var searchJob: Job? = null
    private var previewJob: Job? = null

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    val recentQueries: StateFlow<List<String>> = history.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Ввод текста: сохраняем запрос и запускаем живой автопоиск (debounce 350 мс, от 2 символов). */
    fun onQueryChange(value: String) {
        val text = value.take(120)
        _state.update { it.copy(query = text, error = null) }
        schedulePreview(text)
    }

    /** Распознанный голос: подставляем в строку, сохраняем в историю и сразу ищем. */
    fun onVoiceResult(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        _state.update { it.copy(query = trimmed) }
        search(trimmed)
    }

    fun search(query: String = _state.value.query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        previewJob?.cancel()
        searchJob?.cancel()
        _state.value = SearchUiState(query = trimmed, loading = true)
        searchJob = viewModelScope.launch {
            history.addSearch(trimmed)
            AppGraph.mediaRepository.search(trimmed)
                .onSuccess { found -> _state.update { it.copy(loading = false, results = found) } }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = error.message ?: "Ошибка поиска") }
                }
        }
    }

    fun clearHistory() {
        viewModelScope.launch { history.clearSearch() }
    }

    private fun schedulePreview(text: String) {
        previewJob?.cancel()
        val trimmed = text.trim()
        if (trimmed.length < MIN_PREVIEW_LENGTH) {
            _state.update { it.copy(preview = null) }
            return
        }
        previewJob = viewModelScope.launch {
            delay(PREVIEW_DEBOUNCE_MS)
            val found = AppGraph.mediaRepository.preview(trimmed).getOrNull().orEmpty()
            // Показываем подсказки, только если пользователь ещё не запустил полный поиск.
            _state.update { if (it.results == null) it.copy(preview = found) else it }
        }
    }

    private companion object {
        const val PREVIEW_DEBOUNCE_MS = 350L
        const val MIN_PREVIEW_LENGTH = 2
    }
}
