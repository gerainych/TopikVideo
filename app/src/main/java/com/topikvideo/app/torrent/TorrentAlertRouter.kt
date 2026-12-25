package com.topikvideo.app.torrent

import org.libtorrent4j.AlertListener
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.alerts.AddTorrentAlert
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert

/**
 * Маршрутизация alert'ов libtorrent4j в колбэки [TorrentEngineManager].
 * Вызывается из внутреннего alert-потока сессии, поэтому колбэки должны быть потокобезопасными.
 */
class TorrentAlertRouter(
    private val onAdded: (TorrentHandle) -> Unit,
    private val onMetadata: (TorrentHandle) -> Unit,
    private val onFinished: (TorrentHandle) -> Unit,
    private val onError: (String) -> Unit = {},
) : AlertListener {

    override fun types(): IntArray = intArrayOf(
        AlertType.ADD_TORRENT.swig(),
        AlertType.METADATA_RECEIVED.swig(),
        AlertType.TORRENT_FINISHED.swig(),
    )

    override fun alert(alert: Alert<*>) {
        when (alert.type()) {
            AlertType.ADD_TORRENT -> {
                val addAlert = alert as? AddTorrentAlert ?: return
                val error = addAlert.error()
                if (error.isError) {
                    onError(error.message)
                    return
                }
                val handle = addAlert.handle()
                if (handle.isValid) onAdded(handle)
            }

            AlertType.METADATA_RECEIVED -> {
                val metadataAlert = alert as? MetadataReceivedAlert ?: return
                val handle = metadataAlert.handle()
                if (handle.isValid) onMetadata(handle)
            }

            AlertType.TORRENT_FINISHED -> {
                val finishedAlert = alert as? TorrentFinishedAlert ?: return
                val handle = finishedAlert.handle()
                if (handle.isValid) onFinished(handle)
            }

            else -> Unit
        }
    }
}
