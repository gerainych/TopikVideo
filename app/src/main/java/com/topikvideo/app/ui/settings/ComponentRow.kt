package com.topikvideo.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.data.update.InstallableComponent
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** Строка компонента: название, статус «Установлен»/«Установить» и кнопка действия. */
@Composable
fun ComponentRow(
    component: InstallableComponent,
    installed: Boolean,
    busy: Boolean,
    progress: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TopikColors.FieldBackground)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = component.title,
                style = MaterialTheme.typography.titleMedium,
                color = TopikColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when {
                    busy && progress > 0 -> "Загрузка… $progress%"
                    busy -> "Подготовка…"
                    installed -> "Установлен"
                    else -> "Не установлен"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (installed) TopikColors.Success else TopikColors.TextSecondary,
            )
        }
        TvButton(
            text = when {
                busy -> "Установка…"
                installed -> "Переустановить"
                else -> "Установить"
            },
            enabled = !busy,
            primary = !installed,
            onClick = onClick,
        )
    }
}
