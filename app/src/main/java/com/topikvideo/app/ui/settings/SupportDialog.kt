package com.topikvideo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.topikvideo.app.ui.components.QrCodeImage
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** Текст, который закодирован в QR-коде поддержки. */
const val SUPPORT_QR_TEXT = "Спасибо за попытку! Пока в разработке!"

/** D-Pad диалог «Поддержать проект и автора» с QR-кодом и крупной подписью. */
@Composable
fun SupportDialog(onDismiss: () -> Unit) {
    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = TopikColors.Card) {
            Column(
                modifier = Modifier.widthIn(min = 360.dp, max = 560.dp).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Text(
                    text = "Поддержать проект и автора",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                QrCodeImage(text = SUPPORT_QR_TEXT, modifier = Modifier.size(300.dp))
                Text(
                    text = SUPPORT_QR_TEXT,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TopikColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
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
