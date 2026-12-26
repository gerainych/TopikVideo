package com.topikvideo.app.ui.voice

/** Одноразовая передача распознанного на главном экране запроса в поиск. */
object VoiceQueryBus {
    @Volatile
    var pending: String? = null

    fun post(query: String) {
        pending = query
    }

    fun consume(): String? = pending.also { pending = null }
}
