package com.raul.bloqueador

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Botón de ajustes rápidos para armar la ficha sin salir del juego. */
class FichaTile : TileService() {
    private val handler = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            actualizar()
            if (Ficha.activa()) handler.postDelayed(this, 1000)
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        actualizar()
        handler.removeCallbacks(tic)
        if (Ficha.activa()) handler.postDelayed(tic, 1000)
    }

    override fun onStopListening() {
        handler.removeCallbacks(tic)
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        Ficha.alternar(this)
        actualizar()
        handler.removeCallbacks(tic)
        if (Ficha.activa()) handler.postDelayed(tic, 1000)
    }

    private fun actualizar() {
        val t = qsTile ?: return
        if (Ficha.activa()) {
            t.state = Tile.STATE_ACTIVE
            t.label = "Ficha ${Ficha.segundosRestantes()} s"
        } else {
            t.state = Tile.STATE_INACTIVE
            t.label = getString(R.string.ficha_label)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            t.subtitle = if (Ficha.activa()) "El próximo anuncio se ve" else "Toca antes de pedir la recompensa"
        }
        t.updateTile()
    }
}
