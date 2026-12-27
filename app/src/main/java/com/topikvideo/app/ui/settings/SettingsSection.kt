package com.topikvideo.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.torrent.EngineStatus
import com.topikvideo.app.ui.theme.LocalButtonStyle
import com.topikvideo.app.ui.theme.TopikColors

/** Заголовок экрана «Настройки» и бейдж состояния движка. */
@Composable
fun SettingsHeader(
    engineStatus: EngineStatus,
    trackersCount: Int,
    external: Boolean,
    modifier: Modifier = Modifier,
) {
    // Бейдж под заголовком: рядом он на узком экране сжимал бы текст в столбик.
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "TopikVideo",
            style = MaterialTheme.typography.headlineLarge,
            color = TopikColors.TextPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = com.topikvideo.app.data.AppVersion.full,
            style = MaterialTheme.typography.bodyLarge,
            color = TopikColors.Accent,
        )
        if (!external) {
            Spacer(Modifier.height(6.dp))
            EngineBadge(engineStatus = engineStatus, trackersCount = trackersCount)
        }
    }
}

@Composable
private fun EngineBadge(engineStatus: EngineStatus, trackersCount: Int) {
    val (label, color) = when (engineStatus) {
        EngineStatus.RUNNING -> "Движок: работает" to TopikColors.Success
        EngineStatus.STARTING -> "Движок: запускается" to TopikColors.Accent
        EngineStatus.ERROR -> "Движок: ошибка" to TopikColors.Error
        EngineStatus.STOPPED -> "Движок: остановлен" to TopikColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(TopikColors.Card)
            .border(1.dp, Color(0xFF23262E), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "$label · трекеров: $trackersCount",
            style = MaterialTheme.typography.bodyMedium,
            color = TopikColors.TextSecondary,
        )
    }
}

/** Карточка-секция настроек с заголовком и пояснением. */
@Composable
fun SettingsSection(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Стиль «Классическое меню»: секции-контейнеры с тонкой рамкой и заголовком на верхней грани.
    if (LocalButtonStyle.current == ButtonStyle.CLASSIC) {
        GroupSection(title = title, subtitle = subtitle, modifier = modifier, content = content)
        return
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = TopikColors.Card,
        border = BorderStroke(1.dp, Color(0xFF23262E)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TopikColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TopikColors.TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** Секция-«GroupBox» классического меню: тонкая рамка и заголовок группы на верхней грани. */
@Composable
private fun GroupSection(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFBFC6D2), RoundedCornerShape(4.dp))
                .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
        ) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = Color(0xFFC7CEDA),
                softWrap = true,
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            softWrap = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 12.dp, y = 2.dp)
                .background(TopikColors.Background)
                .padding(horizontal = 6.dp),
        )
    }
}

/** Поле ввода в едином стиле приложения. */
@Composable
fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = TopikColors.TextSecondary.copy(alpha = 0.6f)) },
        singleLine = true,
        isError = isError,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TopikColors.TextPrimary,
            unfocusedTextColor = TopikColors.TextPrimary,
            disabledTextColor = TopikColors.TextSecondary,
            focusedContainerColor = TopikColors.FieldBackground,
            unfocusedContainerColor = TopikColors.FieldBackground,
            disabledContainerColor = TopikColors.FieldBackground.copy(alpha = 0.6f),
            focusedBorderColor = TopikColors.Accent,
            unfocusedBorderColor = TopikColors.Outline,
            disabledBorderColor = TopikColors.Outline.copy(alpha = 0.5f),
            focusedLabelColor = TopikColors.Accent,
            unfocusedLabelColor = TopikColors.TextSecondary,
            disabledLabelColor = TopikColors.TextSecondary.copy(alpha = 0.7f),
            disabledPlaceholderColor = TopikColors.TextSecondary.copy(alpha = 0.5f),
            cursorColor = TopikColors.Accent,
        ),
    )
}

/** Строка статуса/ошибки под элементами настроек. */
@Composable
fun SettingsMessageText(message: SettingsMessage?, modifier: Modifier = Modifier) {
    if (message == null) return
    val (text, color) = when (message) {
        is SettingsMessage.Info -> message.text to TopikColors.Success
        is SettingsMessage.Error -> message.text to TopikColors.Error
    }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyLarge,
        color = color,
    )
}
