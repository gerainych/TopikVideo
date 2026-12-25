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
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.ui.theme.LocalInterfaceMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.ui.details.DetailsScreen
import com.topikvideo.app.ui.details.DetailsViewModel
import com.topikvideo.app.ui.home.HomeActions
import com.topikvideo.app.ui.home.HomeScreen
import com.topikvideo.app.ui.magnet.MagnetDialog
import com.topikvideo.app.ui.playback.PlaybackOverlay
import com.topikvideo.app.ui.playback.PlaybackState
import com.topikvideo.app.ui.playback.PlaybackViewModel
import com.topikvideo.app.ui.playback.VimuContract
import com.topikvideo.app.ui.player.PlayerScreen
import com.topikvideo.app.ui.search.SearchScreen
import com.topikvideo.app.service.TorrentForegroundService
import com.topikvideo.app.ui.settings.SettingsScreen
import com.topikvideo.app.ui.settings.SettingsViewModel
import kotlinx.coroutines.delay

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
    const val DETAILS = "details/{type}/{id}"

    fun details(type: MediaType, id: Int) = "details/${type.name}/$id"
}

/** Граф экранов и общий для них запуск воспроизведения. */
@Composable
fun AppNavigation(playback: PlaybackViewModel = viewModel()) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val playbackState by playback.state.collectAsStateWithLifecycle()
    var magnetDialog by rememberSaveable { mutableStateOf(false) }

    val vimu = rememberLauncherForActivityResult(VimuContract()) { result ->
        AppGraph.sessions.endPlayback(context)
        if (result != null) playback.onExternalResult(result.positionMs, result.durationMs)
    }
    LaunchedEffect(playbackState) {
        val ready = playbackState as? PlaybackState.Ready ?: return@LaunchedEffect
        playback.consume()
        // Сервис нужен только встроенному движку. Запускаем, пока приложение на переднем
        // плане: он должен успеть вызвать startForeground() до ухода в фон (запуск Vimu).
        if (ready.playback.internalEngine) TorrentForegroundService.start(context)
        // Внешний плеер: заранее проверяем, что интент реально резолвится,
        // и сообщаем пользователю, если открыть его не удалось.
        if (ready.playback.player == PlayerType.VIMU) {
            val launchable = VimuContract.buildLaunchIntent(context, ready.playback) != null
            if (launchable && runCatching { vimu.launch(ready.playback) }.isSuccess) {
                return@LaunchedEffect
            }
            Toast.makeText(
                context,
                if (VimuContract.isInstalled(context)) {
                    "Vimu не смог открыть этот поток — запускаем встроенный плеер"
                } else {
                    "Vimu не установлен — запускаем встроенный плеер"
                },
                Toast.LENGTH_LONG,
            ).show()
        }
        // Vimu не установлен или не открылся — показываем встроенный плеер.
        nav.navigate(Routes.PLAYER)
    }

    AppNavHost(nav, playback, onMagnet = { magnetDialog = true })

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
    PlaybackOverlay(playbackState, onCancel = playback::cancel, onDismiss = playback::consume)
}

@Composable
private fun AppNavHost(nav: NavHostController, playback: PlaybackViewModel, onMagnet: () -> Unit) {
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

    // Переходы Navigation по умолчанию — crossfade; в режиме «Производительность» отключаем.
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
            SettingsScreen(viewModel = viewModel(factory = factory))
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
                PlayerScreen(active, onBack = { nav.popBackStack() })
            }
        }
    }
}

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
