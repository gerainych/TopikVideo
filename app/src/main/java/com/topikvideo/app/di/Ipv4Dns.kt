package com.topikvideo.app.di

import java.net.Inet4Address
import java.net.InetAddress
import okhttp3.Dns

/**
 * DNS-резолвер с приоритетом IPv4.
 *
 * На части Android TV (например, Haier) IPv6-адреса резолвятся, но не маршрутизируются,
 * из-за чего запросы «висят» до таймаута. Сортируем IPv4-адреса первыми, чтобы
 * подключение шло по рабочему адресу.
 */
class Ipv4Dns(private val delegate: Dns = Dns.SYSTEM) : Dns {

    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = delegate.lookup(hostname)
        if (addresses.size <= 1) return addresses
        return addresses.sortedBy { if (it is Inet4Address) 0 else 1 }
    }
}
