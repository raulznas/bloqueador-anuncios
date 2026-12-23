package com.raul.bloqueador

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Contadores sencillos de anuncios tapados y dejados ver hoy y en total. */
object Estadisticas {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("estadisticas", Context.MODE_PRIVATE)
    private fun hoy() = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    @Synchronized
    fun contar(c: Context, tapado: Boolean) {
        val p = prefs(c)
        val e = p.edit()
        if (p.getString("dia", "") != hoy()) {
            e.putString("dia", hoy()).putInt("tapados_hoy", 0).putInt("dejados_hoy", 0)
        }
        val claveHoy = if (tapado) "tapados_hoy" else "dejados_hoy"
        val claveTotal = if (tapado) "tapados_total" else "dejados_total"
        val hoyActual = if (p.getString("dia", "") != hoy()) 0 else p.getInt(claveHoy, 0)
        e.putInt(claveHoy, hoyActual + 1)
        e.putInt(claveTotal, p.getInt(claveTotal, 0) + 1)
        e.apply()
    }

    fun tapadosHoy(c: Context): Int = if (prefs(c).getString("dia", "") == hoy()) prefs(c).getInt("tapados_hoy", 0) else 0
    fun dejadosHoy(c: Context): Int = if (prefs(c).getString("dia", "") == hoy()) prefs(c).getInt("dejados_hoy", 0) else 0
    fun tapadosTotal(c: Context): Int = prefs(c).getInt("tapados_total", 0)
}
