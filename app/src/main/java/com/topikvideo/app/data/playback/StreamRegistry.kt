package com.topikvideo.app.data.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Поток, зарегистрированный в локальном HTTP-сервере. */
data class ReadyStream(val url: String, val fileName: String)

/** info-hash → готовый поток; позволяет UI дождаться метаданных торрента. */
class StreamRegistry {

    private val _streams = MutableStateFlow<Map<String, ReadyStream>>(emptyMap())
    val streams: StateFlow<Map<String, ReadyStream>> = _streams.asStateFlow()

    fun put(id: String, stream: ReadyStream) = _streams.update { it + (id to stream) }

    fun remove(id: String) = _streams.update { it - id }
}
