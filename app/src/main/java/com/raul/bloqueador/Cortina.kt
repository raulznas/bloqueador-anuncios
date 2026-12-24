package com.raul.bloqueador

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Pantalla negra que tapa el anuncio mientras AdPass lo analiza o lo cierra.
 * Usa una capa de accesibilidad, así que no necesita el permiso de
 * "mostrar sobre otras apps".
 */
class Cortina(
    private val servicio: AccessibilityService,
    private val alDejarVer: () -> Unit,
    private val alCerrarYa: () -> Unit,
) {
    private val wm = servicio.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    private var vista: View? = null
    private var titulo: TextView? = null
    private var estado: TextView? = null
    private var botonCerrarYa: Button? = null
    private var rueda: ProgressBar? = null

    private fun dp(v: Int): Int = (v * servicio.resources.displayMetrics.density).toInt()

    val visible: Boolean get() = vista != null

    /** analizando = true: todavía no se ha decidido si se deja ver o se cierra. */
    fun mostrar(red: String, analizando: Boolean) {
        if (vista == null) crear()
        ponerModo(red, analizando)
    }

    private fun crear() {
        val caja = LinearLayout(servicio).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        val r = ProgressBar(servicio).apply { isIndeterminate = true }
        val t = TextView(servicio).apply {
            setTextColor(Color.WHITE)
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        }
        val e = TextView(servicio).apply {
            setTextColor(0xFFCAC4D0.toInt())
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(28))
        }
        val dejarVer = Button(servicio).apply {
            text = "Dejar verlo (es de recompensa)"
            setOnClickListener { alDejarVer() }
        }
        val cerrarYa = Button(servicio).apply {
            text = "Cerrarlo ya (es intrusivo)"
            setOnClickListener { alCerrarYa() }
        }
        val quitar = Button(servicio, null, android.R.attr.borderlessButtonStyle).apply {
            text = "Quitar cortina"
            setTextColor(0xFFD0BCFF.toInt())
            setOnClickListener { ocultar() }
        }
        caja.addView(r)
        caja.addView(t)
        caja.addView(e)
        caja.addView(dejarVer)
        caja.addView(cerrarYa)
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
            titulo = t
            estado = e
            botonCerrarYa = cerrarYa
            rueda = r
        } catch (_: Exception) {
        }
    }

    private fun ponerModo(red: String, analizando: Boolean) {
        if (analizando) {
            titulo?.text = "🔎 Analizando anuncio…"
            estado?.text = "AdPass está mirando si es de recompensa ($red)."
            botonCerrarYa?.visibility = View.VISIBLE
            rueda?.visibility = View.VISIBLE
        } else {
            titulo?.text = "🛡️ AdPass ha tapado un anuncio"
            estado?.text = "Cerrando anuncio de $red…"
            botonCerrarYa?.visibility = View.GONE
            rueda?.visibility = View.GONE
        }
    }

    fun ponerEstado(texto: String) {
        estado?.text = texto
    }

    fun ocultar() {
        val v = vista ?: return
        vista = null
        titulo = null
        estado = null
        botonCerrarYa = null
        rueda = null
        try {
            wm.removeView(v)
        } catch (_: Exception) {
        }
    }
}
