package com.raul.bloqueador

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * Sabe CUÁNDO tocas la pantalla (no dónde): una ventana invisible de 1 píxel
 * recibe un aviso cada vez que tocas fuera de ella. Android no da la posición
 * del toque en otras apps, solo el momento, y eso basta: los anuncios de
 * recompensa casi siempre se abren justo después de un toque tuyo.
 */
class DetectorToques(private val servicio: AccessibilityService) {
    private val wm = servicio.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    private var vista: View? = null

    @Volatile
    var ultimoToque: Long = 0L
        private set

    fun msDesdeUltimoToque(): Long? =
        if (ultimoToque == 0L) null else SystemClock.elapsedRealtime() - ultimoToque

    @SuppressLint("ClickableViewAccessibility")
    fun activar(si: Boolean) {
        if (!si) {
            quitar()
            return
        }
        if (vista != null) return
        val v = View(servicio)
        v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_OUTSIDE || e.actionMasked == MotionEvent.ACTION_DOWN) {
                ultimoToque = SystemClock.elapsedRealtime()
            }
            false
        }
        val p = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSPARENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        try {
            wm.addView(v, p)
            vista = v
        } catch (_: Exception) {
        }
    }

    fun quitar() {
        val v = vista ?: return
        vista = null
        try { wm.removeView(v) } catch (_: Exception) {}
    }
}
