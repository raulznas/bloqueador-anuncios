package com.raul.bloqueador

import android.content.Context
import android.content.SharedPreferences

enum class Modo(val titulo: String, val explicacion: String) {
    SIN_TOCAR("Sin tocar", "La app funciona normal, AdPass no hace nada."),
    SIN_ANUNCIOS("Sin anuncios", "Tapa, silencia y cierra todos los anuncios."),
    ELEGIBLES("Elegibles", "Reconoce cada anuncio: cierra los intrusivos y deja ver los de recompensa."),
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

    fun appsVigiladas(c: Context): Int = prefs(c).all.keys.count { it.startsWith("modo_") }

    /** "sistema", "claro" u "oscuro". */
    fun tema(c: Context): String = prefs(c).getString("tema", "sistema") ?: "sistema"
    fun ponerTema(c: Context, v: String) = prefs(c).edit().putString("tema", v).apply()

    /** Segundos que dura el pase una vez activado. */
    fun duracionPase(c: Context): Int = prefs(c).getInt("duracion_ficha", 30)
    fun ponerDuracionPase(c: Context, s: Int) = prefs(c).edit().putInt("duracion_ficha", s).apply()

    /** (Antiguo) Dejar pasar por el nombre interno. Ahora lo hace el reconocimiento automático. */
    fun autoRecompensa(c: Context): Boolean = prefs(c).getBoolean("auto_recompensa", true)
    fun ponerAutoRecompensa(c: Context, v: Boolean) = prefs(c).edit().putBoolean("auto_recompensa", v).apply()

    /** Cómo se activa el pase: "notificacion", "accesibilidad" o "rapidos" (próximamente). */
    fun metodoPase(c: Context): String = prefs(c).getString("metodo_pase", "notificacion") ?: "notificacion"
    fun ponerMetodoPase(c: Context, v: String) = prefs(c).edit().putString("metodo_pase", v).apply()

    /** Si el reconocimiento no lo tiene claro: true = dejarlo ver, false = cerrarlo. */
    fun dudaDejar(c: Context): Boolean = prefs(c).getBoolean("duda_dejar", true)
    fun ponerDudaDejar(c: Context, v: Boolean) = prefs(c).edit().putBoolean("duda_dejar", v).apply()

    /** Preguntar "¿era de recompensa?" después de los anuncios dudosos. */
    fun preguntar(c: Context): Boolean = prefs(c).getBoolean("preguntar", true)
    fun ponerPreguntar(c: Context, v: Boolean) = prefs(c).edit().putBoolean("preguntar", v).apply()

    /** Silenciar el sonido mientras la cortina tapa un anuncio. */
    fun silenciar(c: Context): Boolean = prefs(c).getBoolean("silenciar", true)
    fun ponerSilenciar(c: Context, v: Boolean) = prefs(c).edit().putBoolean("silenciar", v).apply()

}
