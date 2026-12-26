package com.topikvideo.app.di

import java.util.Collections

/** Кольцевой буфер последних сетевых ошибок — попадает в отчёт разработчику. */
object NetworkErrorLog {

    private const val MAX = 20
    private val errors = Collections.synchronizedList(ArrayDeque<String>())

    fun record(message: String) {
        synchronized(errors) {
            if (errors.size >= MAX) errors.removeAt(0)
            errors.add(message)
        }
    }

    fun snapshot(): List<String> = synchronized(errors) { errors.toList() }

    fun clear() = synchronized(errors) { errors.clear() }
}
