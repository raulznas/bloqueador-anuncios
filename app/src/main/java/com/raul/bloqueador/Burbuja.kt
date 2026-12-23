package com.raul.bloqueador

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.abs

/**
 * Burbuja flotante con la ficha. Un toque la arma (verde con cuenta atrás),
 * otro toque la quita. Se puede arrastrar.
 */
class Burbuja(private val servicio: AccessibilityService) {
    private val wm = servicio.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var vista: TextView? = null
    private var params: WindowManager.LayoutParams? = null

    private val oyenteFicha: () -> Unit = { handler.post { refrescar() } }

    private val tic = object : Runnable {
        override fun run() {
            refrescar()
            if (Ficha.activa()) handler.postDelayed(this, 500)
        }
    }

    init {
        Ficha.escuchar(oyenteFicha)
    }

    private fun dp(v: Int): Int = (v * servicio.resources.displayMetrics.density).toInt()

    fun mostrar(si: Boolean) {
        if (si && Ajustes.burbuja(servicio)) crear() else quitar()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun crear() {
        if (vista != null) return
        val tam = dp(52)
        val v = TextView(servicio).apply {
            gravity = Gravity.CENTER
            textSize = 20f
            setTextColor(0xFFFFFFFF.toInt())
            elevation = dp(6).toFloat()
        }
        val (x, y) = Ajustes.posicionBurbuja(servicio)
        val p = WindowManager.LayoutParams(
            tam, tam,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

        var inicioX = 0
        var inicioY = 0
        var tocaX = 0f
        var tocaY = 0f
        var arrastrando = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    inicioX = p.x; inicioY = p.y
                    tocaX = e.rawX; tocaY = e.rawY
                    arrastrando = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - tocaX
                    val dy = e.rawY - tocaY
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) arrastrando = true
                    if (arrastrando) {
                        p.x = inicioX + dx.toInt()
                        p.y = inicioY + dy.toInt()
                        try { wm.updateViewLayout(v, p) } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (arrastrando) {
                        Ajustes.ponerPosicionBurbuja(servicio, p.x, p.y)
                    } else {
                        Ficha.alternar(servicio)
                    }
                    true
                }
                else -> false
            }
        }
        try {
            wm.addView(v, p)
            vista = v
            params = p
            refrescar()
        } catch (_: Exception) {
        }
    }

    fun refrescar() {
        val v = vista ?: return
        val fondo = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        if (Ficha.activa()) {
            fondo.setColor(0xEE2E7D32.toInt())
            v.text = Ficha.segundosRestantes().toString()
            v.textSize = 18f
            handler.removeCallbacks(tic)
            handler.postDelayed(tic, 500)
        } else {
            fondo.setColor(0xAA424242.toInt())
            v.text = "🎁"
            v.textSize = 20f
        }
        v.background = fondo
    }

    fun quitar() {
        val v = vista ?: return
        vista = null
        params = null
        handler.removeCallbacks(tic)
        try { wm.removeView(v) } catch (_: Exception) {}
    }

    fun destruir() {
        quitar()
        Ficha.dejarDeEscuchar(oyenteFicha)
    }
}
