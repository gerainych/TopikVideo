package com.topikvideo.app.torrent

import org.libtorrent4j.AlertListener
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.swig.settings_pack

/** Создание и настройка сессии libtorrent4j (DHT bootstrap, лимиты, очередь alert'ов). */
object TorrentSessionFactory {

    /**
     * DHT bootstrap-узлы — libtorrent-роутеры, соответствующие доменам из AGENTS.md:
     * - https://bittorrent.com        → router.bittorrent.com:6881
     * - https://utorrent.com          → router.utorrent.com:6881
     * - https://transmissionbt.com    → router.transmissionbt.com:6881
     * - https://dht.libtorrent.org:25401 → dht.libtorrent.org:25401
     */
    const val DHT_BOOTSTRAP_NODES: String =
        "dht.libtorrent.org:25401,router.bittorrent.com:6881," +
            "router.utorrent.com:6881,router.transmissionbt.com:6881"

    private const val ALERT_QUEUE_SIZE = 1000
    private const val MAX_CONNECTIONS = 400

    /** Создаёт, настраивает и запускает сессию. Блокирующий вызов — вызывать с IO-диспетчера. */
    fun create(alertListener: AlertListener): SessionManager {
        val manager = object : SessionManager() {
            override fun defaultDhtBootstrapNodes(): String = DHT_BOOTSTRAP_NODES
        }
        manager.addListener(alertListener)
        manager.start(SessionParams(buildSettings()))
        return manager
    }

    /** Порт прослушивания сессии по первому listen-endpoint'у (или null, если ещё неизвестен). */
    fun listenPort(manager: SessionManager): Int? {
        val endpoint = runCatching { manager.listenEndpoints()?.firstOrNull() }.getOrNull() ?: return null
        return endpoint.substringAfterLast(':', "").toIntOrNull()
    }

    private fun buildSettings(): SettingsPack = SettingsPack.defaultSettings().apply {
        setEnableDht(true)
        setDhtBootstrapNodes(DHT_BOOTSTRAP_NODES)
        setEnableLsd(true)
        // UPnP/NAT-PMP на Android TV не нужны и только создают лишние сокеты.
        setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), false)
        setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), false)
        alertQueueSize(ALERT_QUEUE_SIZE)
        connectionsLimit(MAX_CONNECTIONS)
    }
}
