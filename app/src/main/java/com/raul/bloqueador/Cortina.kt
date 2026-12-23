package com.raul.bloqueador

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Pantalla negra que tapa el anuncio mientras el Portero lo cierra.
 * Usa una capa de accesibilidad, así que no necesita el permiso de
 * "mostrar sobre otras apps".
 */
class Cortina(
    private val servicio: AccessibilityService,
    private val alDejarVer: () -> Unit,
) {
    private val wm = servicio.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    private var vista: View? = null
    private var textoEstado: TextView? = null

    private fun dp(v: Int): Int = (v * servicio.resources.displayMetrics.density).toInt()

    val visible: Boolean get() = vista != null

    fun mostrar(red: String) {
        if (vista != null) {
            textoEstado?.text = "Cerrando anuncio de $red…"
            return
        }
        val caja = LinearLayout(servicio).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        val titulo = TextView(servicio).apply {
            text = "🛡️ AdPass ha tapado un anuncio"
            setTextColor(Color.WHITE)
            textSize = 24f
            gravity = Gravity.CENTER
        }
        val estado = TextView(servicio).apply {
            text = "Cerrando anuncio de $red…"
            setTextColor(0xFFBDBDBD.toInt())
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(28))
        }
        val dejarVer = Button(servicio).apply {
            text = "Dejar verlo (era de recompensa)"
            setOnClickListener { alDejarVer() }
        }
        val quitar = Button(servicio).apply {
            text = "Quitar cortina y cerrarlo yo"
            setOnClickListener { ocultar() }
        }
        caja.addView(titulo)
        caja.addView(estado)
        caja.addView(dejarVer)
        caja.addView(quitar)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        )
        try {
            wm.addView(caja, params)
            vista = caja
            textoEstado = estado
        } catch (_: Exception) {
        }
    }

    fun ponerEstado(texto: String) {
        textoEstado?.text = texto
    }

    fun ocultar() {
        val v = vista ?: return
        vista = null
        textoEstado = null
        try {
            wm.removeView(v)
        } catch (_: Exception) {
        }
    }
}
