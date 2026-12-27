package com.topikvideo.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.topikvideo.app.data.settings.ButtonStyle

/** Текущий выбранный стиль кнопок интерфейса (настройка «Стиль кнопок»). */
val LocalButtonStyle = staticCompositionLocalOf { ButtonStyle.MODERN }
