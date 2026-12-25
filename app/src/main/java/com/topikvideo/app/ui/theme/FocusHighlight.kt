package com.topikvideo.app.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.topikvideo.app.data.settings.InterfaceMode

/**
 * Единый кликабельный элемент для пульта и сенсора: при фокусе — светлая рамка (и увеличение в «Качестве»).
 * Фон задаётся после этого модификатора и обрезается по [shape].
 */
fun Modifier.tvClickable(
    shape: Shape,
    enabled: Boolean = true,
    focusedScale: Float = 1.06f,
    onClick: () -> Unit,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    // В режиме «Производительность» фокус обозначается только рамкой, без зума.
    val zoom = if (LocalInterfaceMode.current == InterfaceMode.QUALITY) {
        val scale by animateFloatAsState(if (focused) focusedScale else 1f, label = "focusScale")
        Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    } else {
        Modifier
    }
    this
        .onFocusChanged { focused = it.isFocused }
        .then(zoom)
        .border(3.dp, if (focused) TopikColors.FocusBorder else Color.Transparent, shape)
        .clip(shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
}
