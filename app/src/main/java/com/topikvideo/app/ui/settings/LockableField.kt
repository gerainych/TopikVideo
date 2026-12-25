package com.topikvideo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.TvCheckbox

/**
 * Текстовое поле, заблокированное от случайного нажатия пультом.
 *
 * По умолчанию ввод выключен (поле пропускается фокусом D-Pad). Редактирование
 * активирует чекбокс справа от поля.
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
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsTextField(
            value = value,
            onValueChange = { if (unlocked) onValueChange(it) },
            label = label,
            placeholder = placeholder,
            enabled = unlocked,
            modifier = Modifier.weight(1f),
            keyboardOptions = keyboardOptions,
        )
        TvCheckbox(checked = unlocked, onCheckedChange = { unlocked = it })
    }
}
