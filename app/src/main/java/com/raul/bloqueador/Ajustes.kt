package com.raul.bloqueador

import android.content.Context
import android.content.SharedPreferences

enum class Modo(val titulo: String, val explicacion: String, val color: Int) {
    SIN_TOCAR("Sin tocar", "La app funciona normal", 0xFF757575.toInt()),
    SIN_ANUNCIOS("Sin anuncios", "Tapa y cierra todos los anuncios", 0xFFC62828.toInt()),
    ELEGIBLES("Elegibles", "Cierra los intrusivos y deja los que tú pidas", 0xFF2E7D32.toInt());
}

object Ajustes {
    private fun prefs(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    fun modo(c: Context, paquete: String): Modo {
        val nombre = prefs(c).getString("modo_$paquete", null) ?: return Modo.SIN_TOCAR
        return try {
            Modo.valueOf(nombre)
        } catch (e: IllegalArgumentException) {
            Modo.SIN_TOCAR
        }
    }

    fun ponerModo(c: Context, paquete: String, modo: Modo) {
        val e = prefs(c).edit()
        if (modo == Modo.SIN_TOCAR) e.remove("modo_$paquete") else e.putString("modo_$paquete", modo.name)
        e.apply()
    }

    /** Segundos que dura la ficha una vez armada. */
    fun duracionFicha(c: Context): Int = prefs(c).getInt("duracion_ficha", 30)
    fun ponerDuracionFicha(c: Context, s: Int) = prefs(c).edit().putInt("duracion_ficha", s).apply()

    /** Si el anuncio parece de recompensa por su nombre interno, dejarlo pasar sin ficha. */
    fun autoRecompensa(c: Context): Boolean = prefs(c).getBoolean("auto_recompensa", true)
    fun ponerAutoRecompensa(c: Context, v: Boolean) = prefs(c).edit().putBoolean("auto_recompensa", v).apply()

    /** Mostrar la burbuja flotante en los juegos en modo Elegibles. */
    fun burbuja(c: Context): Boolean = prefs(c).getBoolean("burbuja", true)
    fun ponerBurbuja(c: Context, v: Boolean) = prefs(c).edit().putBoolean("burbuja", v).apply()

    /** Silenciar el sonido mientras la cortina tapa un anuncio. */
    fun silenciar(c: Context): Boolean = prefs(c).getBoolean("silenciar", true)
    fun ponerSilenciar(c: Context, v: Boolean) = prefs(c).edit().putBoolean("silenciar", v).apply()

    fun posicionBurbuja(c: Context): Pair<Int, Int> =
        Pair(prefs(c).getInt("burbuja_x", 0), prefs(c).getInt("burbuja_y", 400))

    fun ponerPosicionBurbuja(c: Context, x: Int, y: Int) =
        prefs(c).edit().putInt("burbuja_x", x).putInt("burbuja_y", y).apply()
}
