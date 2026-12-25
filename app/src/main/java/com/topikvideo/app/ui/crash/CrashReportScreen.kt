package com.topikvideo.app.ui.crash

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.theme.TopikColors

/** Текст ошибки прошлого запуска. Блоки фокусируются, чтобы список листался пультом. */
@Composable
fun CrashReportScreen(report: String, onContinue: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val blocks = remember(report) { report.lines().chunked(LINES_PER_BLOCK).map { it.joinToString("\n") } }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "В прошлый раз приложение завершилось с ошибкой",
            style = MaterialTheme.typography.headlineSmall,
            color = TopikColors.Error,
        )
        TvButton("Продолжить", onContinue, Modifier.focusRequester(focus), primary = true)
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(blocks) { block ->
                var focused by remember { mutableStateOf(false) }
                Text(
                    text = block,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .background(if (focused) TopikColors.Card else TopikColors.Background)
                        .focusable()
                        .padding(4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = TopikColors.TextSecondary,
                )
            }
        }
    }
}

private const val LINES_PER_BLOCK = 6
