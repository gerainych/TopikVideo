package com.topikvideo.app.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.TvCheckbox
import com.topikvideo.app.ui.theme.TopikColors

/**
 * Текстовое поле, заблокированное от случайного нажатия пультом.
 *
 * По умолчанию ввод выключен, но левая колонка остаётся фокусируемой: при листании
 * вверх/вниз фокус не «прыгает» на правый чекбокс. Переход на чекбокс — только
 * кнопкой «Вправо» на пульте (пространственная навигация).
 */
@Composable
fun SettingsLockableField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var lockedFocused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                // Заблокированное поле всё равно принимает фокус, чтобы удерживать
                // его в левой колонке при вертикальной навигации.
                .focusable(enabled = !unlocked)
                .onFocusChanged { lockedFocused = it.isFocused }
                .then(
                    if (unlocked) {
                        Modifier
                    } else {
                        Modifier.border(
                            width = 2.dp,
                            color = if (lockedFocused) TopikColors.FocusBorder else Color.Transparent,
                            shape = RoundedCornerShape(14.dp),
                        )
                    },
                ),
        ) {
            SettingsTextField(
                value = value,
                onValueChange = { if (unlocked) onValueChange(it) },
                label = label,
                placeholder = placeholder,
                enabled = unlocked,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = keyboardOptions,
            )
        }
        TvCheckbox(checked = unlocked, onCheckedChange = { unlocked = it })
    }
}
