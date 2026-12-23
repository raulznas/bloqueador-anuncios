package com.raul.bloqueador

import android.accessibilityservice.AccessibilityService
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * El Portero: vigila qué pantalla abre cada app. Si un juego abre la pantalla
 * de un anuncio, decide según el modo de ese juego:
 *  - Sin tocar: nada.
 *  - Sin anuncios: cortina + cerrar.
 *  - Elegibles: si hay ficha (o parece de recompensa) se deja ver; si no, cortina + cerrar.
 *
 * Nunca cierra el juego: solo pulsa la X del anuncio o "atrás" mientras
 * la pantalla de delante sigue siendo la del anuncio.
 */
class PorteroService : AccessibilityService() {

    companion object {
        @Volatile
        var activo: Boolean = false
            private set

        private const val PASO_MS = 700L
        private const val MAX_INTENTOS = 70        // ≈ 50 segundos
        private const val MAX_ATRAS = 12
    }

    private enum class Decision { PERMITIR, BLOQUEAR }

    private class Sesion(
        val paquete: String,
        val clase: String,
        val red: String,
        var decision: Decision,
        val inicio: Long = SystemClock.elapsedRealtime(),
    ) {
        var intentos = 0
        var atras = 0
        var ventanaAnuncio: Int = -1
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var cortina: Cortina
    private lateinit var burbuja: Burbuja
    private var audio: AudioManager? = null
    private var silenciado = false

    private var paqueteDelante: String? = null
    private var claseDelante: String = ""
    private var sesion: Sesion? = null
    private val clasesVistas = HashSet<String>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        activo = true
        audio = getSystemService(AUDIO_SERVICE) as AudioManager
        cortina = Cortina(this) { dejarVerAMano() }
        burbuja = Burbuja(this)
        Registro.anotar(this, "Portero activado")
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        activo = false
        handler.removeCallbacksAndMessages(null)
        if (::cortina.isInitialized) cortina.ocultar()
        if (::burbuja.isInitialized) burbuja.destruir()
        quitarSilencio()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val paquete = e.packageName?.toString() ?: return
        val clase = e.className?.toString() ?: ""

        // Ignoramos lo nuestro, la barra de notificaciones y el teclado.
        if (paquete == packageName || paquete == "com.android.systemui") return
        if (clase.startsWith("android.inputmethodservice")) return

        paqueteDelante = paquete
        claseDelante = clase
        val modo = Ajustes.modo(this, paquete)

        val esAnuncio = AnunciosConocidos.esAnuncio(clase)

        // Apuntamos las pantallas nuevas de los juegos vigilados: sirve para ampliar la lista.
        if (modo != Modo.SIN_TOCAR && clase.isNotEmpty() && clasesVistas.add("$paquete/$clase")) {
            if (!esAnuncio && pareceAnuncioDesconocido(clase)) {
                Registro.anotar(this, "❔ $paquete abrió $clase (¿anuncio no reconocido?)")
            }
        }

        if (esAnuncio) {
            alAbrirseAnuncio(paquete, clase, modo)
        } else {
            val s = sesion
            if (s != null && (s.paquete != paquete || esPantallaNormal(clase))) {
                terminarSesion("volvió al juego")
            }
            burbuja.mostrar(modo == Modo.ELEGIBLES)
        }
    }

    /** Pantallas que claramente no son el anuncio (no las ventanitas genéricas). */
    private fun esPantallaNormal(clase: String): Boolean =
        clase.isNotEmpty() && !clase.startsWith("android.")

    private fun pareceAnuncioDesconocido(clase: String): Boolean {
        val c = clase.lowercase()
        return (c.contains(".ads.") || c.contains("adactivity") || c.contains("interstitial") ||
            c.contains("reward") || c.contains("fullscreen")) && !c.startsWith("android.")
    }

    private fun alAbrirseAnuncio(paquete: String, clase: String, modo: Modo) {
        val red = AnunciosConocidos.red(clase) ?: "desconocida"
        val nombre = AnunciosConocidos.nombreCorto(clase)

        // Segunda pantalla del mismo anuncio (p. ej. la tarjeta final): misma decisión.
        val actual = sesion
        if (actual != null) {
            val reciente = SystemClock.elapsedRealtime() - actual.inicio < 90_000
            if (actual.paquete == paquete && actual.clase != clase && reciente) {
                if (actual.decision == Decision.BLOQUEAR) {
                    actual.ventanaAnuncio = -1
                    empezarCierre()
                }
                return
            }
            // Sesión antigua que no se cerró bien: la damos por terminada.
            terminarSesion("nuevo anuncio")
        }

        burbuja.quitar()

        if (modo == Modo.SIN_TOCAR) {
            return
        }

        val tipo = AnunciosConocidos.tipoPorNombre(clase)
        val (decision, motivo) = when (modo) {
            Modo.SIN_ANUNCIOS -> Decision.BLOQUEAR to "modo sin anuncios"
            Modo.ELEGIBLES -> when {
                Ficha.activa() -> {
                    Ficha.gastar(this)
                    Decision.PERMITIR to "tenías ficha"
                }
                Ajustes.autoRecompensa(this) && tipo == AnunciosConocidos.Tipo.RECOMPENSA ->
                    Decision.PERMITIR to "parece de recompensa"
                else -> Decision.BLOQUEAR to "sin ficha"
            }
            Modo.SIN_TOCAR -> Decision.PERMITIR to "sin tocar"
        }

        sesion = Sesion(paquete, clase, red, decision)
        Estadisticas.contar(this, decision == Decision.BLOQUEAR)
        val icono = if (decision == Decision.PERMITIR) "✅ DEJADO" else "🛡️ TAPADO"
        Registro.anotar(this, "$icono  $paquete  ·  $red ($nombre, ${tipo.texto})  ·  $motivo")

        if (decision == Decision.BLOQUEAR) {
            cortina.mostrar(red)
            silenciar()
            empezarCierre()
        }
    }

    // ---------- Cierre del anuncio ----------

    private val pasoCierre = object : Runnable {
        override fun run() = intentarCerrar()
    }

    private fun empezarCierre() {
        handler.removeCallbacks(pasoCierre)
        handler.postDelayed(pasoCierre, 500)
    }

    private fun intentarCerrar() {
        val s = sesion ?: return
        if (s.decision != Decision.BLOQUEAR) return

        s.intentos++
        if (s.intentos > MAX_INTENTOS) {
            Registro.anotar(this, "⚠️ No pude cerrar el anuncio de ${s.red} en ${s.paquete}")
            cortina.ponerEstado("No he podido cerrarlo. Pulsa \"Quitar cortina\" y ciérralo tú.")
            return
        }

        val ventana = ventanaDelJuego(s.paquete)
        if (ventana == null) {
            handler.postDelayed(pasoCierre, PASO_MS)
            return
        }
        // Recordamos qué ventana es la del anuncio. Si cambia, el anuncio ya se cerró.
        if (s.ventanaAnuncio == -1) {
            s.ventanaAnuncio = ventana.id
        } else if (ventana.id != s.ventanaAnuncio && !AnunciosConocidos.esAnuncio(claseDelante)) {
            terminarSesion("ventana cambiada")
            return
        }

        if (!AnunciosConocidos.esAnuncio(claseDelante)) {
            // Por seguridad: si lo de delante ya no es un anuncio, no tocamos nada.
            terminarSesion("ya no está delante")
            return
        }

        val raiz = ventana.root
        val boton = if (raiz != null) buscarBotonCerrar(raiz) else null
        if (boton != null) {
            val pulsado = pulsar(boton)
            if (pulsado) {
                cortina.ponerEstado("Pulsando cerrar…")
            }
        } else if (s.intentos % 2 == 0 && s.atras < MAX_ATRAS) {
            s.atras++
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
        handler.postDelayed(pasoCierre, PASO_MS)
    }

    private fun ventanaDelJuego(paquete: String): AccessibilityWindowInfo? {
        val lista = try { windows } catch (_: Exception) { return null }
        return lista
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .filter { it.root?.packageName?.toString() == paquete }
            .maxByOrNull { it.layer }
    }

    private val palabrasCerrar = listOf(
        "close", "cerrar", "skip", "saltar", "omitir", "×", "✕", "✖", "x", "close ad", "skip ad",
        "skip video", "cerrar anuncio", "omitir anuncio", "dismiss", "no thanks", "no, gracias",
    )

    private fun buscarBotonCerrar(raiz: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val cola = ArrayDeque<AccessibilityNodeInfo>()
        cola.add(raiz)
        var revisados = 0
        while (cola.isNotEmpty() && revisados < 600) {
            val n = cola.removeFirst()
            revisados++
            if (n.isVisibleToUser && esBotonCerrar(n)) return n
            for (i in 0 until n.childCount) {
                n.getChild(i)?.let { cola.add(it) }
            }
        }
        return null
    }

    private fun esBotonCerrar(n: AccessibilityNodeInfo): Boolean {
        val textos = listOfNotNull(n.text?.toString(), n.contentDescription?.toString())
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && it.length <= 24 }
        if (textos.any { t -> palabrasCerrar.any { t == it } }) return true
        if (textos.any { t -> t.startsWith("close") || t.startsWith("cerrar") || t.startsWith("skip") }) return true
        val id = n.viewIdResourceName?.lowercase() ?: return false
        val nombreId = id.substringAfter(":id/")
        return nombreId.contains("close") || nombreId.contains("skip") || nombreId == "x"
    }

    private fun pulsar(n: AccessibilityNodeInfo): Boolean {
        var actual: AccessibilityNodeInfo? = n
        var saltos = 0
        while (actual != null && saltos < 4) {
            if (actual.isClickable && actual.isEnabled) {
                return actual.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            actual = actual.parent
            saltos++
        }
        return false
    }

    private fun terminarSesion(motivo: String) {
        val s = sesion ?: return
        sesion = null
        handler.removeCallbacks(pasoCierre)
        if (s.decision == Decision.BLOQUEAR) {
            val seg = (SystemClock.elapsedRealtime() - s.inicio) / 1000.0
            Registro.anotar(this, "   ↳ cerrado en ${"%.1f".format(seg)} s")
        }
        cortina.ocultar()
        quitarSilencio()
        val modo = paqueteDelante?.let { Ajustes.modo(this, it) } ?: Modo.SIN_TOCAR
        burbuja.mostrar(modo == Modo.ELEGIBLES)
    }

    /** El usuario pulsó "Dejar verlo" en la cortina. */
    private fun dejarVerAMano() {
        val s = sesion
        if (s != null) {
            s.decision = Decision.PERMITIR
            Registro.anotar(this, "   ↳ ✅ lo dejaste ver a mano (${s.red}, ${AnunciosConocidos.nombreCorto(s.clase)})")
        }
        handler.removeCallbacks(pasoCierre)
        cortina.ocultar()
        quitarSilencio()
    }

    // ---------- Sonido ----------

    private fun silenciar() {
        if (silenciado || !Ajustes.silenciar(this)) return
        try {
            audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            silenciado = true
        } catch (_: Exception) {
        }
    }

    private fun quitarSilencio() {
        if (!silenciado) return
        try {
            audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        } catch (_: Exception) {
        }
        silenciado = false
    }
}
