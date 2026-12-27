package com.topikvideo.app

import android.app.UiModeManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.topikvideo.app.crash.CrashReporter
import com.topikvideo.app.data.settings.AppLanguage
import com.topikvideo.app.data.settings.AppStrings
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.di.AppGraph
import com.topikvideo.app.ui.crash.CrashReportScreen
import com.topikvideo.app.ui.navigation.AppNavigation
import com.topikvideo.app.ui.theme.LocalButtonStyle
import com.topikvideo.app.ui.theme.LocalInterfaceMode
import com.topikvideo.app.ui.theme.TopikTheme

/** Единственная Activity приложения (Android TV и смартфоны/планшеты). */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // На смартфонах/планшетах разворачиваем в горизонтальный режим; Android TV не трогаем.
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiModeManager?.currentModeType != Configuration.UI_MODE_TYPE_TELEVISION) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        setContent {
            TopikTheme {
                var report by remember { mutableStateOf(CrashReporter.read(this)) }
                val text = report
                if (text == null) {
                    AppContent()
                } else {
                    CrashReportScreen(text) {
                        CrashReporter.clear(this)
                        report = try {
                            AppGraph.init(applicationContext)
                            null
                        } catch (error: Throwable) {
                            CrashReporter.save(this, error)
                            CrashReporter.read(this)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppContent() {
    val mode by produceState(InterfaceMode.PERFORMANCE) {
        AppGraph.interfaceMode().collect { value = it }
    }
    val scale by produceState(1f) {
        AppGraph.uiScalePercent().collect { value = it / 100f }
    }
    val buttonStyle by produceState(ButtonStyle.MODERN) {
        AppGraph.buttonStyle().collect { value = it }
    }
    // Интерфейс всегда на русском (без принудительного перевода под язык/регион).
    val strings = remember { AppStrings(AppLanguage.RUSSIAN) }
    // Масштаб применяется через density в корне темы — мгновенно, без перезапуска.
    val base = LocalDensity.current
    val density = remember(base, scale) {
        Density(density = base.density * scale, fontScale = base.fontScale * scale)
    }
    CompositionLocalProvider(
        LocalInterfaceMode provides mode,
        LocalButtonStyle provides buttonStyle,
        com.topikvideo.app.data.settings.LocalAppStrings provides strings,
        LocalDensity provides density,
    ) {
        AppNavigation()
    }
}
