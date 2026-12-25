package com.topikvideo.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.MediaSummary
import kotlinx.coroutines.Job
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
    val error: String? = null,
)

class SearchViewModel : ViewModel() {

    private val history = AppGraph.historyRepository
    private var searchJob: Job? = null

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    val recentQueries: StateFlow<List<String>> = history.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onQueryChange(value: String) = _state.update { it.copy(query = value.take(120)) }

    fun search(query: String = _state.value.query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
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
}
