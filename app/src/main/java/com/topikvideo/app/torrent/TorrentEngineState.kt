package com.topikvideo.app.torrent

/** Состояние torrent-движка для UI и диагностики. */
enum class EngineStatus {
    STOPPED,
    STARTING,
    RUNNING,
    ERROR,
}

data class TorrentEngineState(
    val status: EngineStatus = EngineStatus.STOPPED,
    val listenPort: Int? = null,
    val message: String? = null,
)
