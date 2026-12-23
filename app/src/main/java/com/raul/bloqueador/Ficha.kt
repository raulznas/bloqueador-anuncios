package com.raul.bloqueador

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.service.quicksettings.TileService

/**
 * La "ficha": mientras está activa, el siguiente anuncio que aparezca se deja ver.
 * Todo vive en el mismo proceso (servicio de accesibilidad, ajuste rápido y app).
 */
object Ficha {
    @Volatile
    private var hasta = 0L

    private val oyentes = mutableListOf<() -> Unit>()

    fun activa(): Boolean = SystemClock.elapsedRealtime() < hasta

    fun segundosRestantes(): Int {
        val ms = hasta - SystemClock.elapsedRealtime()
        return if (ms <= 0) 0 else ((ms + 999) / 1000).toInt()
    }

    fun armar(c: Context) {
        hasta = SystemClock.elapsedRealtime() + Ajustes.duracionFicha(c) * 1000L
        avisar(c)
    }

    fun gastar(c: Context) {
        hasta = 0L
        avisar(c)
    }

    fun alternar(c: Context) {
        if (activa()) gastar(c) else armar(c)
    }

    fun escuchar(oyente: () -> Unit) {
        synchronized(oyentes) { oyentes.add(oyente) }
    }

    fun dejarDeEscuchar(oyente: () -> Unit) {
        synchronized(oyentes) { oyentes.remove(oyente) }
    }

    private fun avisar(c: Context) {
        val copia = synchronized(oyentes) { oyentes.toList() }
        copia.forEach { it() }
        try {
            TileService.requestListeningState(c, ComponentName(c, FichaTile::class.java))
        } catch (_: Exception) {
        }
    }
}
