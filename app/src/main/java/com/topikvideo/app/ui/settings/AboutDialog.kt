package com.topikvideo.app.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.topikvideo.app.BuildConfig
import com.topikvideo.app.R
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** Карточка «О программе» с информацией о разработчике и версии. */
@Composable
fun AboutDialog(onDismiss: () -> Unit, onWriteToDeveloper: () -> Unit) {
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(
                modifier = Modifier.widthIn(min = 360.dp, max = 520.dp).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Фирменный TV-баннер ToVi Cinema вверху диалога.
                Image(
                    painter = painterResource(R.drawable.ic_launcher_banner),
                    contentDescription = "ToVi Cinema",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Text(
                    text = "О программе",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                AboutRow("Разработчик", "Gerainych")
                AboutRow("Дата создания", "Декабрь 2026")
                AboutRow(
                    "Версия приложения",
                    com.topikvideo.app.data.AppVersion.full,
                )
                // Прямой email автора нигде не отображается: связь — через скрытую форму.
                TvButton(
                    text = "Написать разработчику",
                    onClick = onWriteToDeveloper,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
                TvButton(
                    text = "Закрыть",
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(focus),
                )
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.widthIn(min = 170.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = TopikColors.TextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = TopikColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
