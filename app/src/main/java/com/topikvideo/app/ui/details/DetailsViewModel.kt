package com.topikvideo.app.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.topikvideo.app.data.history.WatchHistoryEntity
import com.topikvideo.app.data.online.JsParserPayload
import com.topikvideo.app.data.settings.Languages
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.MediaDetails
import com.topikvideo.app.domain.model.MediaType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DetailsViewModel(private val type: MediaType, private val id: Int) : ViewModel() {

    private val repository = AppGraph.mediaRepository
    private val historyKey = WatchHistoryEntity.mediaKey(type, id)

    private val _state = MutableStateFlow(DetailsUiState())
    val state: StateFlow<DetailsUiState> = _state.asStateFlow()

    private var seasonJob: Job? = null
    private var releasesJob: Job? = null
    private var onlineJob: Job? = null

    init {
        viewModelScope.launch {
            AppGraph.settingsRepository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        audioLanguage = Languages.resolveAudioCode(settings.audioLanguage, settings.uiLanguage),
                    )
                }
            }
        }
        viewModelScope.launch {
            AppGraph.historyRepository.observeWatch(historyKey).collect { entry ->
                _state.update { it.copy(history = entry) }
            }
        }
        viewModelScope.launch {
            AppGraph.favoritesRepository.observeIsFavorite(historyKey).collect { favorite ->
                _state.update { it.copy(isFavorite = favorite) }
            }
        }
        load()
    }

    /** Добавляет или удаляет текущий тайтл из избранного. */
    fun toggleFavorite() {
        val summary = _state.value.details?.summary ?: return
        viewModelScope.launch { AppGraph.favoritesRepository.toggle(summary) }
    }

    fun load() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            repository.details(type, id)
                .onSuccess { details ->
                    _state.update { it.copy(details = details) }
                    if (type == MediaType.MOVIE) {
                        loadReleases()
                    } else {
                        val last = AppGraph.historyRepository.observeWatch(historyKey).first()
                        val season = last?.season ?: details.seasons.firstOrNull()?.number
                        if (season != null) selectSeason(season, last?.episode)
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(error = error.message ?: "Не удалось загрузить карточку") }
                }
        }
    }

    fun selectSeason(season: Int, episode: Int? = null) {
        seasonJob?.cancel()
        releasesJob?.cancel()
        _state.update {
            it.copy(season = season, episode = null, episodes = emptyList(), catalog = null, releasesLoading = true)
        }
        seasonJob = viewModelScope.launch {
            val loaded = repository.season(id, season).getOrNull()?.episodes?.map { it.number }.orEmpty()
            // Если TMDB не отдал серии, строим список по их количеству.
            val count = _state.value.details?.seasons?.firstOrNull { it.number == season }?.episodeCount ?: 0
            val episodes = loaded.ifEmpty { (1..maxOf(count, 1)).toList() }
            _state.update { it.copy(episodes = episodes) }
            selectEpisode(episode?.takeIf { it in episodes } ?: episodes.first())
        }
    }

    fun selectEpisode(episode: Int) {
        _state.update { it.copy(episode = episode) }
        loadReleases()
    }

    fun setFilter(filter: ReleaseFilterState) = _state.update { it.copy(filter = filter) }

    fun loadReleases() {
        val current = _state.value
        val details = current.details ?: return
        releasesJob?.cancel()
        _state.update { it.copy(catalog = null, releasesLoading = true, releasesError = null, releasesNotice = null) }
        // Прямые онлайн-потоки от внешних JS-парсеров ищутся параллельно с торрентами.
        loadOnline(details, current.season, current.episode)
        releasesJob = viewModelScope.launch {
            try {
                // Потоковый агрегатор: снимок приходит, как только ответил первый источник,
                // остальные раздачи дописываются фоном — кнопка «Смотреть» активна сразу.
                repository.releaseStream(details, current.season, current.episode).collect { found ->
                    _state.update {
                        it.copy(catalog = found.catalog, releasesLoading = false, releasesNotice = found.notice)
                    }
                }
                _state.update { it.copy(releasesLoading = false) }
            } catch (error: kotlin.coroutines.cancellation.CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update {
                    it.copy(releasesLoading = false, releasesError = error.message ?: "Ошибка поиска")
                }
            }
        }
    }

    /** Запускает активные внешние JS-парсеры и добавляет онлайн-потоки в общий список. */
    private fun loadOnline(details: MediaDetails, season: Int?, episode: Int?) {
        onlineJob?.cancel()
        _state.update { it.copy(onlineOptions = emptyList()) }
        onlineJob = viewModelScope.launch {
            val configs = runCatching { AppGraph.settingsRepository.settings.first().jsParsers }
                .getOrDefault(emptyList())
            if (configs.none { it.enabled && it.url.startsWith("http", ignoreCase = true) }) return@launch
            val payload = JsParserPayload(
                tmdbId = details.summary.id,
                imdbId = details.imdbId,
                title = details.summary.title,
                originalTitle = details.summary.originalTitle,
                year = details.summary.year,
                season = season,
                episode = episode,
            )
            val streams = AppGraph.onlineStreamRepository.search(configs, payload)
            _state.update { it.copy(onlineOptions = streams.map(OnlineOptionsMapper::toOption)) }
        }
    }
}
