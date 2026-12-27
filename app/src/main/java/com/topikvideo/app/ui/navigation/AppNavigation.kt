package com.topikvideo.app.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.topikvideo.app.data.history.WatchHistoryEntity
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.data.settings.Languages
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.ui.details.DetailsScreen
import com.topikvideo.app.ui.details.DetailsViewModel
import com.topikvideo.app.ui.details.QuickPlaySelector
import com.topikvideo.app.ui.home.HomeActions
import com.topikvideo.app.ui.home.HomeScreen
import com.topikvideo.app.ui.magnet.MagnetDialog
import com.topikvideo.app.ui.playback.ActivePlayback
import com.topikvideo.app.ui.playback.ExternalPlayerContract
import com.topikvideo.app.ui.playback.ExternalPlayerLauncher
import com.topikvideo.app.ui.playback.PlayRequest
import com.topikvideo.app.ui.playback.PlaybackOverlay
import com.topikvideo.app.ui.playback.PlaybackState
import com.topikvideo.app.ui.playback.PlaybackViewModel
import com.topikvideo.app.ui.playback.PlayerChooserDialog
import com.topikvideo.app.ui.player.PlayerScreen
import com.topikvideo.app.ui.search.SearchScreen
import com.topikvideo.app.ui.settings.SettingsScreen
import com.topikvideo.app.ui.settings.SettingsViewModel
import com.topikvideo.app.ui.theme.LocalInterfaceMode
import com.topikvideo.app.service.TorrentForegroundService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
    const val DETAILS = "details/{type}/{id}"

    fun details(type: MediaType, id: Int) = "details/${type.name}/$id"
}

/** Кандидат на автозапуск следующей серии. */
private data class NextEpisodeCandidate(val media: MediaSummary, val season: Int, val episode: Int)

/** Граф экранов и общий для них запуск воспроизведения. */
@Composable
fun AppNavigation(playback: PlaybackViewModel = viewModel()) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playbackState by playback.state.collectAsStateWithLifecycle()
    var magnetDialog by rememberSaveable { mutableStateOf(false) }

    // Язык аудиодорожки и автозапуск серий берём из настроек.
    val audioLanguage by produceState("ru") {
        AppGraph.settingsRepository.settings.collect { settings ->
            value = Languages.resolveAudioCode(settings.audioLanguage, settings.uiLanguage)
        }
    }
    val autoplayNext by produceState(true) {
        AppGraph.settingsRepository.settings.collect { value = it.autoplayNextEpisode }
    }

    var autoNextCount by remember { mutableIntStateOf(0) }

    // Ищет следующую (dir = +1) или предыдущую (dir = -1) серию через TMDB.
    suspend fun resolveEpisode(current: ActivePlayback, dir: Int): NextEpisodeCandidate? {
        val id = current.tmdbId ?: return null
        if (current.mediaType != MediaType.TV) return null
        val details = AppGraph.mediaRepository.details(MediaType.TV, id).getOrNull() ?: return null
        val number: Pair<Int, Int>? = if (dir >= 0) {
            val season = details.seasons.firstOrNull { it.number == current.season }
            when {
                season != null && current.episode + 1 <= season.episodeCount ->
                    current.season to (current.episode + 1)
                else -> details.seasons.map { it.number }.filter { it > current.season }
                    .minOrNull()?.let { it to 1 }
            }
        } else if (current.episode - 1 >= 1) {
            current.season to (current.episode - 1)
        } else {
            val prevSeason = details.seasons.map { it.number }.filter { it < current.season }.maxOrNull()
            val count = prevSeason?.let { s -> details.seasons.firstOrNull { it.number == s }?.episodeCount } ?: 0
            prevSeason?.takeIf { count > 0 }?.let { it to count }
        }
        return number?.let { (s, e) -> NextEpisodeCandidate(details.summary, s, e) }
    }

    fun playCandidate(candidate: NextEpisodeCandidate) {
        scope.launch {
            val withReleases = AppGraph.mediaRepository
                .detailsWithReleases(MediaType.TV, candidate.media.id, candidate.season, candidate.episode)
                .getOrNull() ?: return@launch
            val catalog = withReleases.releases.getOrNull() ?: return@launch
            val option = QuickPlaySelector.best(catalog) ?: return@launch
            playback.play(
                PlayRequest(
                    source = option.source,
                    media = candidate.media,
                    episode = EpisodeRef(candidate.season, candidate.episode),
                ),
            )
        }
    }

    // Автопереход в конце серии: запускается сразу, без диалога; защитный лимит 3 серии подряд.
    fun scheduleNextEpisode(current: ActivePlayback) {
        if (!autoplayNext) return
        if (current.mediaType != MediaType.TV || current.tmdbId == null) return
        if (autoNextCount >= MAX_AUTO_NEXT) return
        scope.launch {
            resolveEpisode(current, +1)?.let { candidate ->
                autoNextCount++
                playCandidate(candidate)
            }
        }
    }

    // Ручное переключение серии из плеера: сразу, без подтверждений и без лимита автопросмотра.
    fun changeEpisode(dir: Int) {
        val current = playback.active ?: return
        autoNextCount = 0
        scope.launch {
            resolveEpisode(current, dir)?.let { playCandidate(it) }
        }
    }

    val externalLauncher = rememberLauncherForActivityResult(ExternalPlayerContract()) { result ->
        AppGraph.sessions.endPlayback(context)
        if (result != null) {
            playback.onExternalResult(result.positionMs, result.durationMs)
            val completed = result.endBy == "playback_completion" ||
                (result.durationMs > 0 && result.positionMs.toDouble() / result.durationMs >= 0.9)
            if (completed) playback.active?.let(::scheduleNextEpisode)
        }
    }
    var chooser by remember { mutableStateOf(false) }

    // Запускает внешний плеер; при неудаче показывает уведомление и возвращает false.
    fun launchExternal(target: ActivePlayback): Boolean {
        val launchable = ExternalPlayerLauncher.buildIntent(context, target) != null
        if (launchable && runCatching { externalLauncher.launch(target) }.isSuccess) return true
        Toast.makeText(
            context,
            "Не удалось открыть ${PlayerCatalog.displayName(target.player)} — запускаем встроенный плеер",
            Toast.LENGTH_LONG,
        ).show()
        return false
    }

    LaunchedEffect(playbackState) {
        val ready = playbackState as? PlaybackState.Ready ?: return@LaunchedEffect
        playback.consume()
        if (ready.playback.internalEngine) TorrentForegroundService.start(context)
        when {
            ready.playback.player == PlayerType.ASK -> chooser = true
            ready.playback.player == PlayerType.EXOPLAYER -> nav.navigate(Routes.PLAYER)
            !launchExternal(ready.playback) -> nav.navigate(Routes.PLAYER)
        }
    }

    AppNavHost(
        nav = nav,
        playback = playback,
        audioLanguage = audioLanguage,
        onEpisodeEnded = { playback.active?.let(::scheduleNextEpisode) },
        onNextEpisode = { changeEpisode(1) },
        onPreviousEpisode = { changeEpisode(-1) },
        onMagnet = { magnetDialog = true },
    )

    // Выход из приложения — только по двойному нажатию Back на главном экране.
    val backEntry by nav.currentBackStackEntryAsState()
    val onHome = backEntry?.destination?.route == Routes.HOME
    var exitArmed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(exitArmed) {
        if (exitArmed) {
            delay(EXIT_CONFIRM_MS)
            exitArmed = false
        }
    }
    BackHandler(enabled = onHome) {
        if (exitArmed) {
            context.findActivity()?.finish()
        } else {
            exitArmed = true
            Toast.makeText(context, "Нажмите «Назад» ещё раз для выхода", Toast.LENGTH_SHORT).show()
        }
    }

    if (magnetDialog) {
        MagnetDialog(
            onPlay = {
                magnetDialog = false
                playback.playMagnet(it)
            },
            onDismiss = { magnetDialog = false },
        )
    }
    if (chooser) {
        PlayerChooserDialog(
            onConfirm = { type, rememberChoice ->
                chooser = false
                if (rememberChoice) {
                    AppGraph.appScope.launch { AppGraph.settingsRepository.setPreferredPlayer(type) }
                }
                val target = playback.resolvePlayer(type)
                if (target == null || type == PlayerType.EXOPLAYER || !launchExternal(target)) {
                    nav.navigate(Routes.PLAYER)
                }
            },
            onDismiss = { chooser = false },
        )
    }

    PlaybackOverlay(playbackState, onCancel = playback::cancel, onDismiss = playback::consume)
}

@Composable
private fun AppNavHost(
    nav: NavHostController,
    playback: PlaybackViewModel,
    audioLanguage: String,
    onEpisodeEnded: () -> Unit,
    onNextEpisode: () -> Unit,
    onPreviousEpisode: () -> Unit,
    onMagnet: () -> Unit,
) {
    val openMedia = { media: MediaSummary -> nav.navigate(Routes.details(media.type, media.id)) }
    val openSettings = { nav.navigate(Routes.SETTINGS) }
    val openHistory = { entry: WatchHistoryEntity ->
        val type = entry.mediaType
        val id = entry.mediaId
        if (type != null && id != null) {
            nav.navigate(Routes.details(type, id))
        } else {
            entry.magnetUri?.let { playback.playMagnet(it, entry.title) }
        }
        Unit
    }

    val fade = LocalInterfaceMode.current == InterfaceMode.QUALITY
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        enterTransition = { if (fade) fadeIn(tween(FADE_MS)) else EnterTransition.None },
        exitTransition = { if (fade) fadeOut(tween(FADE_MS)) else ExitTransition.None },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                HomeActions(
                    onSearch = { nav.navigate(Routes.SEARCH) },
                    onMagnet = onMagnet,
                    onSettings = openSettings,
                    onOpenMedia = openMedia,
                    onOpenHistory = openHistory,
                ),
            )
        }
        composable(Routes.SEARCH) { SearchScreen(onOpenMedia = openMedia) }
        composable(Routes.SETTINGS) {
            val factory = SettingsViewModel.factory(
                settingsRepository = AppGraph.settingsRepository,
                trackersRepository = AppGraph.trackersRepository,
                engineState = AppGraph.engineState,
                externalTorrServerClient = AppGraph.externalTorrServerClient,
            )
            SettingsScreen(
                viewModel = viewModel(factory = factory),
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.DETAILS) { entry ->
            val type = MediaType.valueOf(entry.arguments?.getString("type").orEmpty())
            val id = entry.arguments?.getString("id").orEmpty().toInt()
            val factory = viewModelFactory { initializer { DetailsViewModel(type, id) } }
            DetailsScreen(viewModel(factory = factory), onPlay = playback::play, onSettings = openSettings)
        }
        composable(Routes.PLAYER) {
            val active = playback.active
            if (active == null) {
                LaunchedEffect(Unit) { nav.popBackStack() }
            } else {
                PlayerScreen(
                    playback = active,
                    audioLanguage = audioLanguage,
                    onEnded = onEpisodeEnded,
                    onNextEpisode = onNextEpisode,
                    onPreviousEpisode = onPreviousEpisode,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}

/** Максимум серий, запускаемых подряд без участия пользователя. */
private const val MAX_AUTO_NEXT = 3

/** Время, в течение которого повторное нажатие Back считается подтверждением выхода. */
private const val EXIT_CONFIRM_MS = 2000L
private const val FADE_MS = 300

/** Достаёт Activity из цепочки Context (LocalContext не всегда сама Activity). */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
