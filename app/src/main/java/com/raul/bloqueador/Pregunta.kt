package com.raul.bloqueador

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Pregunta rápida abajo de la pantalla después de un anuncio dudoso:
 * "¿Era de recompensa? Sí / No". Desaparece sola a los pocos segundos.
 */
class Pregunta(private val servicio: AccessibilityService) {
    private val wm = servicio.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var vista: View? = null
    private val ocultarLuego = Runnable { quitar() }

    private fun dp(v: Int): Int = (v * servicio.resources.displayMetrics.density).toInt()

    fun mostrar(texto: String, alResponder: (Boolean) -> Unit) {
        quitar()
        val caja = LinearLayout(servicio).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(8), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xF2322F37.toInt())
            }
            elevation = dp(8).toFloat()
        }
        val etiqueta = TextView(servicio).apply {
            this.text = texto
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
        }
        fun boton(t: String, si: Boolean) = Button(servicio, null, android.R.attr.borderlessButtonStyle).apply {
            text = t
            setTextColor(0xFFD0BCFF.toInt())
            setOnClickListener {
                quitar()
                alResponder(si)
            }
        }
        caja.addView(etiqueta, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        caja.addView(boton("Sí", true))
        caja.addView(boton("No", false))

        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            horizontalMargin = 0.04f
            y = dp(72)
        }
        try {
            wm.addView(caja, p)
            vista = caja
            handler.postDelayed(ocultarLuego, 9000)
        } catch (_: Exception) {
        }
    }

    fun quitar() {
        handler.removeCallbacks(ocultarLuego)
        val v = vista ?: return
        vista = null
        try { wm.removeView(v) } catch (_: Exception) {}
    }
}
