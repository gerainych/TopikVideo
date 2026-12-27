package com.topikvideo.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.topikvideo.app.data.history.WatchHistoryEntity
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeCatalog(
    val loading: Boolean = true,
    val error: String? = null,
    val newMovies: List<MediaSummary> = emptyList(),
    val newShows: List<MediaSummary> = emptyList(),
    val popular: List<MediaSummary> = emptyList(),
    /** Есть ли следующая страница для новинок / популярного. */
    val freshHasMore: Boolean = false,
    val popularHasMore: Boolean = false,
    /** Идёт догрузка следующей страницы. */
    val freshLoadingMore: Boolean = false,
    val popularLoadingMore: Boolean = false,
)

/** Результаты подгрузки каталога выбранного жанра (/discover). */
data class GenreDiscover(
    val loading: Boolean = false,
    val movies: List<MediaSummary> = emptyList(),
    val shows: List<MediaSummary> = emptyList(),
)

class HomeViewModel : ViewModel() {

    private val repository = AppGraph.mediaRepository
    private val retries = MutableStateFlow(0)

    private val _catalog = MutableStateFlow(HomeCatalog())
    val catalog: StateFlow<HomeCatalog> = _catalog.asStateFlow()

    /** Выбранный жанр фильтра (null — «Все»). */
    private val _selectedGenre = MutableStateFlow<Int?>(null)
    val selectedGenre: StateFlow<Int?> = _selectedGenre.asStateFlow()

    private val _discover = MutableStateFlow(GenreDiscover())
    val discover: StateFlow<GenreDiscover> = _discover.asStateFlow()
    private var discoverJob: Job? = null

    /** Избранное (закладки) в виде карточек каталога. */
    val favorites: StateFlow<List<MediaSummary>> = AppGraph.favoritesRepository.favorites
        .map { list -> list.map { it.toSummary() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Номер последней загруженной страницы каждого списка. */
    private var freshPage = 1
    private var popularPage = 1

    /** Конфигурация TMDB, для которой каталог уже запрашивается или загружен. */
    private var requestedConfig: Triple<String, String, String>? = null

    /** Досмотренные фильмы в «Продолжить просмотр» не показываются. */
    val continueWatching: StateFlow<List<WatchHistoryEntity>> = AppGraph.historyRepository.watchHistory
        .map { list -> list.filterNot { it.isFinished && it.mediaType != MediaType.TV } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // Мгновенно показываем последний успешный каталог из локального кэша,
        // чтобы интерфейс отрисовался даже при обрыве сети.
        HomeCatalogCache.load(AppGraph.appContext)?.let { cached ->
            _catalog.value = cached
        }
        viewModelScope.launch {
            // Каталог стартует ровно один раз при создании ViewModel. Повторный запрос
            // выполняется только при реальном изменении TMDB-настроек или по нажатию
            // кнопки «Повторить». Ошибка (Error state) НЕ запускает новый запрос сама —
            // иначе экран уходил бы в бесконечный цикл обращений к TMDB.
            try {
                val tmdbConfig = AppGraph.settingsRepository.settings
                    .map { Triple(it.tmdbApiKey, it.tmdbApiUrl, it.tmdbImageUrl) }
                    .distinctUntilChanged()
                combine(tmdbConfig, retries) { config, attempt -> config to attempt }
                    .collectLatest { (config, attempt) ->
                        // attempt == 0 — первичная загрузка; конфиг сравниваем, чтобы одно и
                        // то же значение не вызывало повторную загрузку (защита от цикла).
                        if (attempt == 0 && config == requestedConfig) return@collectLatest
                        requestedConfig = config
                        load()
                    }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showError(error)
            }
        }
    }

    fun retry() = retries.update { it + 1 }

    /** Обновление каталога при открытии главного экрана. */
    fun refreshCatalog() {
        if (!_catalog.value.loading) retry()
    }

    /** Выбор жанра фильтра: «Все» (null) или идентификатор жанра TMDB. */
    fun selectGenre(genreId: Int?) {
        if (_selectedGenre.value == genreId) return
        _selectedGenre.value = genreId
        discoverJob?.cancel()
        if (genreId == null) {
            _discover.value = GenreDiscover()
            return
        }
        loadDiscover(genreId)
    }

    /** Подгружает /discover/movie и /discover/tv для выбранного жанра. */
    private fun loadDiscover(genreId: Int) {
        _discover.value = GenreDiscover(loading = true)
        discoverJob = viewModelScope.launch {
            val movies = async { repository.discoverPage(MediaType.MOVIE, genreId) }
            val shows = async { repository.discoverPage(MediaType.TV, genreId) }
            val moviePage = runCatching { movies.await() }.getOrNull()?.getOrNull()
            val showPage = runCatching { shows.await() }.getOrNull()?.getOrNull()
            // Пока грузилось, пользователь мог переключить жанр — не перетираем новое состояние.
            if (_selectedGenre.value != genreId) return@launch
            _discover.value = GenreDiscover(
                loading = false,
                movies = moviePage?.movies.orEmpty(),
                shows = showPage?.shows.orEmpty(),
            )
        }
    }

    fun removeFromHistory(key: String) {
        viewModelScope.launch { AppGraph.historyRepository.removeWatch(key) }
    }

    /** Подгружает следующую страницу «Популярного» без дублей уже показанных карточек. */
    fun loadMorePopular() {
        val state = _catalog.value
        if (state.popularLoadingMore || !state.popularHasMore) return
        _catalog.update { it.copy(popularLoadingMore = true) }
        viewModelScope.launch {
            runCatching { repository.trendingPage(popularPage + 1) }
                .onSuccess { result ->
                    popularPage += 1
                    _catalog.update { current ->
                        val page = result.getOrNull()
                        if (page == null) current.copy(popularLoadingMore = false)
                        else current.copy(
                            popular = (current.popular + interleave(page.movies, page.shows))
                                .distinctBy { "${it.type}:${it.id}" },
                            popularHasMore = page.hasMore,
                            popularLoadingMore = false,
                        )
                    }
                    HomeCatalogCache.save(AppGraph.appContext, _catalog.value)
                }
                .onFailure { _catalog.update { it.copy(popularLoadingMore = false) } }
        }
    }

    /** Подгружает следующую страницу «Новинок» (фильмы + сериалы) без дублей. */
    fun loadMoreFresh() {
        val state = _catalog.value
        if (state.freshLoadingMore || !state.freshHasMore) return
        _catalog.update { it.copy(freshLoadingMore = true) }
        viewModelScope.launch {
            runCatching { repository.freshPage(freshPage + 1) }
                .onSuccess { result ->
                    freshPage += 1
                    _catalog.update { current ->
                        val page = result.getOrNull()
                        if (page == null) current.copy(freshLoadingMore = false)
                        else current.copy(
                            newMovies = (current.newMovies + page.movies)
                                .distinctBy { "${it.type}:${it.id}" },
                            newShows = (current.newShows + page.shows)
                                .distinctBy { "${it.type}:${it.id}" },
                            freshHasMore = page.hasMore,
                            freshLoadingMore = false,
                        )
                    }
                    HomeCatalogCache.save(AppGraph.appContext, _catalog.value)
                }
                .onFailure { _catalog.update { it.copy(freshLoadingMore = false) } }
        }
    }

    private suspend fun load() {
        // Не стираем уже показанный (в т.ч. кэшированный) контент: только помечаем загрузку.
        _catalog.update {
            it.copy(
                loading = it.newMovies.isEmpty() && it.newShows.isEmpty() && it.popular.isEmpty(),
                error = null,
            )
        }
        freshPage = 1
        popularPage = 1
        try {
            supervisorScope {
                val fresh = async { repository.freshPage(1) }
                val trending = async { repository.trendingPage(1) }
                val freshResult = fresh.await()
                val trendingResult = trending.await()
                val freshPageResult = freshResult.getOrNull()
                val trendingPageResult = trendingResult.getOrNull()
                val hasContent = freshPageResult != null || trendingPageResult != null
                _catalog.value = HomeCatalog(
                    loading = false,
                    error = (freshResult.exceptionOrNull() ?: trendingResult.exceptionOrNull())
                        ?.let { it.message ?: "Не удалось загрузить каталог" },
                    newMovies = freshPageResult?.movies.orEmpty(),
                    newShows = freshPageResult?.shows.orEmpty(),
                    popular = trendingPageResult?.let { interleave(it.movies, it.shows) }.orEmpty(),
                    freshHasMore = freshPageResult?.hasMore == true,
                    popularHasMore = trendingPageResult?.hasMore == true,
                )
                // Обновляем кэш только при успешном ответе, чтобы не потерять прошлые данные.
                if (hasContent) HomeCatalogCache.save(AppGraph.appContext, _catalog.value)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            showError(error)
        }
    }

    private fun showError(error: Exception) {
        _catalog.update {
            it.copy(loading = false, error = error.message ?: "Не удалось загрузить каталог")
        }
    }

    private fun interleave(first: List<MediaSummary>, second: List<MediaSummary>): List<MediaSummary> =
        (0 until maxOf(first.size, second.size)).flatMap { index ->
            listOfNotNull(first.getOrNull(index), second.getOrNull(index))
        }
}
