package com.raul.bloqueador

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import kotlin.math.roundToInt

/**
 * El Portero: vigila qué pantalla abre cada app. Si un juego abre la pantalla
 * de un anuncio, decide según el modo de ese juego:
 *  - Sin tocar: nada.
 *  - Sin anuncios: cortina + cerrar.
 *  - Elegibles: si hay pase activo, se deja ver. Si no, lo tapa 1–2 s mientras lo
 *    analiza (textos, si tocaste antes, lo aprendido de ese juego) y decide.
 *
 * Nunca cierra el juego: solo pulsa la X del anuncio o "atrás" mientras
 * la pantalla de delante sigue siendo la del anuncio.
 */
class PorteroService : AccessibilityService() {

    companion object {
        @Volatile
        var activo: Boolean = false
            private set

        @Volatile
        var instancia: PorteroService? = null
            private set

        private const val PASO_MS = 700L
        private const val MAX_INTENTOS = 70        // ≈ 50 segundos
        private const val MAX_ATRAS = 12
        private const val MUESTRA_MS = 350L
        private const val MUESTRAS = 6             // ≈ 2 segundos de análisis
        private const val TOQUE_RECIENTE_MS = 3000L
    }

    private enum class Decision { ANALIZANDO, PERMITIR, BLOQUEAR }

    private class Sesion(
        val paquete: String,
        val clase: String,
        val red: String,
        val modo: Modo,
        var decision: Decision,
        var motivo: String,
        val inicio: Long = SystemClock.elapsedRealtime(),
    ) {
        val rasgos = LinkedHashSet<String>()
        var probabilidad = 0.5
        var dudosa = false
        var muestras = 0
        var huellaId = 0L
        var guardada = false
        var etiquetaPendiente: Aprendizaje.Etiqueta? = null
        var pendienteExplicita = false
        var intentos = 0
        var atras = 0
        var ventanaAnuncio: Int = -1
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var cortina: Cortina
    private lateinit var detector: DetectorToques
    private lateinit var pregunta: Pregunta
    private var audio: AudioManager? = null
    private var silenciado = false

    private var paqueteDelante: String? = null
    private var claseDelante: String = ""
    private var sesion: Sesion? = null
    private val clasesVistas = HashSet<String>()
    private val ultimoAnuncio = HashMap<String, Long>()

    // ---------- Ciclo de vida ----------

    override fun onServiceConnected() {
        super.onServiceConnected()
        activo = true
        audio = getSystemService(AUDIO_SERVICE) as AudioManager
        cortina = Cortina(this, alDejarVer = { dejarVerAMano() }, alCerrarYa = { cerrarYa() })
        detector = DetectorToques(this)
        pregunta = Pregunta(this)
        instancia = this
        Pase.escuchar(oyentePase)
        aplicarMetodoPase()
        Registro.anotar(this, "Portero activado")
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        activo = false
        instancia = null
        Pase.dejarDeEscuchar(oyentePase)
        NotificacionPase.quitar(this)
        handler.removeCallbacksAndMessages(null)
        if (::cortina.isInitialized) cortina.ocultar()
        if (::detector.isInitialized) detector.quitar()
        if (::pregunta.isInitialized) pregunta.quitar()
        quitarSilencio()
        super.onDestroy()
    }

    // ---------- Eventos de pantalla ----------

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

        // Apuntamos pantallas nuevas que parecen anuncios pero no reconocemos.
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
                terminarSesion()
            }
            mostrarAyudas(modo)
        }
    }

    private var ultimoAnotado: String? = null

    private fun mostrarAyudas(modo: Modo) {
        val elegibles = modo == Modo.ELEGIBLES
        detector.activar(elegibles)
        val paquete = paqueteDelante
        val nuevo = paquete != ultimoAnotado
        if (nuevo) ultimoAnotado = paquete
        if (elegibles && paquete != null && Ajustes.metodoPase(this) == "notificacion") {
            val fallo = NotificacionPase.mostrar(this, paquete, nombreJuego(paquete))
            if (nuevo) {
                Registro.anotar(
                    this,
                    if (fallo == null) "▶️ ${nombreJuego(paquete)} (Elegibles) · notificación del pase mostrada"
                    else "▶️ ${nombreJuego(paquete)} (Elegibles) · ⚠️ no pude mostrar la notificación: $fallo"
                )
            }
        } else {
            NotificacionPase.quitar(this)
            if (nuevo && paquete != null && modo != Modo.SIN_TOCAR) {
                Registro.anotar(this, "▶️ ${nombreJuego(paquete)} (${modo.titulo})")
            }
        }
    }

    private fun nombreJuego(paquete: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(paquete, 0)).toString()
    } catch (_: Exception) {
        paquete
    }

    private fun esPantallaNormal(clase: String): Boolean =
        clase.isNotEmpty() && !clase.startsWith("android.")

    private fun pareceAnuncioDesconocido(clase: String): Boolean {
        val c = clase.lowercase()
        return (c.contains(".ads.") || c.contains("adactivity") || c.contains("interstitial") ||
            c.contains("reward") || c.contains("fullscreen")) && !c.startsWith("android.")
    }

    // ---------- Un anuncio se abre ----------

    private fun alAbrirseAnuncio(paquete: String, clase: String, modo: Modo) {
        val red = AnunciosConocidos.red(clase) ?: "desconocida"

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
            terminarSesion()
        }

        pregunta.quitar()
        if (modo == Modo.SIN_TOCAR) return

        val ahora = SystemClock.elapsedRealtime()
        val msToque = detector.msDesdeUltimoToque()
        val anterior = ultimoAnuncio[paquete]?.let { ahora - it }
        ultimoAnuncio[paquete] = ahora

        val s = Sesion(paquete, clase, red, modo, Decision.ANALIZANDO, "")
        s.rasgos.add("red:$red")
        s.rasgos.add("clase:${AnunciosConocidos.nombreCorto(clase)}")
        when (AnunciosConocidos.tipoPorNombre(clase)) {
            AnunciosConocidos.Tipo.RECOMPENSA -> s.rasgos.add("nombre:recompensa")
            AnunciosConocidos.Tipo.INTRUSIVO -> s.rasgos.add("nombre:intrusivo")
            AnunciosConocidos.Tipo.DESCONOCIDO -> {}
        }
        s.rasgos.add(if (msToque != null && msToque < TOQUE_RECIENTE_MS) "toque:si" else "toque:no")
        s.rasgos.add(Aprendizaje.rasgoTiempoAnterior(anterior))
        sesion = s

        when {
            modo == Modo.SIN_ANUNCIOS -> {
                s.decision = Decision.BLOQUEAR
                s.motivo = "modo sin anuncios"
                Estadisticas.contar(this, tapado = true)
                anotar(s)
                cortina.mostrar(red, analizando = false)
                silenciar()
                empezarCierre()
                return
            }
            Pase.activa() -> {
                Pase.gastar(this)
                s.decision = Decision.PERMITIR
                s.motivo = "tenías el pase activo"
                s.etiquetaPendiente = Aprendizaje.Etiqueta.RECOMPENSA
                s.pendienteExplicita = true
                Estadisticas.contar(this, tapado = false)
                anotar(s)
            }
            else -> {
                s.decision = Decision.ANALIZANDO
                cortina.mostrar(red, analizando = true)
                silenciar()
            }
        }
        // En Elegibles siempre muestreamos: para decidir o, con pase, para aprender.
        handler.removeCallbacks(pasoMuestreo)
        handler.postDelayed(pasoMuestreo, MUESTRA_MS)
    }

    // ---------- Análisis del anuncio ----------

    private val pasoMuestreo = object : Runnable {
        override fun run() = muestrear()
    }

    private fun muestrear() {
        val s = sesion ?: return
        s.muestras++
        val ventana = ventanaDelJuego(s.paquete)
        val raiz = ventana?.root
        if (raiz != null) {
            s.rasgos.addAll(Aprendizaje.rasgosDeTexto(textoDe(raiz)))
        }

        if (s.decision == Decision.ANALIZANDO) {
            val pred = Aprendizaje.predecir(this, s.paquete, s.rasgos)
            s.probabilidad = pred.probabilidad
            val muySeguro = pred.probabilidad >= 0.85 || pred.probabilidad <= 0.15
            if ((s.muestras >= 2 && muySeguro) || s.muestras >= MUESTRAS) {
                decidir(s, pred)
            }
        }

        if (s.muestras >= MUESTRAS) {
            guardarHuella(s)
        } else {
            handler.postDelayed(pasoMuestreo, MUESTRA_MS)
        }
    }

    private fun decidir(s: Sesion, pred: Aprendizaje.Prediccion) {
        val pct = (pred.probabilidad * 100).roundToInt()
        when (pred.confianza) {
            Aprendizaje.Confianza.RECOMPENSA -> {
                s.decision = Decision.PERMITIR
                s.motivo = "reconocido como recompensa ($pct %)"
            }
            Aprendizaje.Confianza.INTRUSIVO -> {
                s.decision = Decision.BLOQUEAR
                s.motivo = "reconocido como intrusivo (${100 - pct} %)"
            }
            Aprendizaje.Confianza.DUDA -> {
                s.dudosa = true
                if (Ajustes.dudaDejar(this)) {
                    s.decision = Decision.PERMITIR
                    s.motivo = "dudoso ($pct % recompensa), se deja ver"
                } else {
                    s.decision = Decision.BLOQUEAR
                    s.motivo = "dudoso ($pct % recompensa), se cierra"
                }
            }
        }
        Estadisticas.contar(this, tapado = s.decision == Decision.BLOQUEAR)
        anotar(s)
        if (s.decision == Decision.PERMITIR) {
            cortina.ocultar()
            quitarSilencio()
        } else {
            cortina.mostrar(s.red, analizando = false)
            empezarCierre()
        }
    }

    private fun guardarHuella(s: Sesion) {
        if (s.guardada || s.modo != Modo.ELEGIBLES) return
        s.guardada = true
        s.huellaId = System.currentTimeMillis()
        Aprendizaje.registrar(
            this,
            Aprendizaje.Huella(
                id = s.huellaId,
                paquete = s.paquete,
                red = s.red,
                clase = AnunciosConocidos.nombreCorto(s.clase),
                rasgos = s.rasgos.toList(),
                dejado = s.decision != Decision.BLOQUEAR,
                motivo = s.motivo,
                probabilidad = s.probabilidad,
                etiqueta = s.etiquetaPendiente,
                explicita = s.pendienteExplicita,
            )
        )
    }

    private fun etiquetar(s: Sesion, e: Aprendizaje.Etiqueta, explicita: Boolean) {
        if (s.guardada) {
            Aprendizaje.etiquetar(this, s.huellaId, e, explicita)
        } else if (explicita || !s.pendienteExplicita) {
            s.etiquetaPendiente = e
            s.pendienteExplicita = explicita
        }
    }

    private fun textoDe(raiz: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        val cola = ArrayDeque<AccessibilityNodeInfo>()
        cola.add(raiz)
        var revisados = 0
        while (cola.isNotEmpty() && revisados < 800) {
            val n = cola.removeFirst()
            revisados++
            n.text?.let { sb.append(it).append(' ') }
            n.contentDescription?.let { sb.append(it).append(' ') }
            n.viewIdResourceName?.let { sb.append(it.substringAfter(":id/").replace('_', ' ')).append(' ') }
            for (i in 0 until n.childCount) n.getChild(i)?.let { cola.add(it) }
        }
        return sb.toString()
    }

    private fun anotar(s: Sesion) {
        val icono = if (s.decision == Decision.BLOQUEAR) "🛡️ TAPADO" else "✅ DEJADO"
        Registro.anotar(
            this,
            "$icono  ${s.paquete}  ·  ${s.red} (${AnunciosConocidos.nombreCorto(s.clase)})  ·  ${s.motivo}"
        )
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
            cortina.ponerEstado("No he podido cerrarlo. Pulsa «Quitar cortina» y ciérralo tú.")
            return
        }

        val ventana = ventanaDelJuego(s.paquete)
        if (ventana == null) {
            handler.postDelayed(pasoCierre, PASO_MS)
            return
        }
        if (s.ventanaAnuncio == -1) {
            s.ventanaAnuncio = ventana.id
        } else if (ventana.id != s.ventanaAnuncio && !AnunciosConocidos.esAnuncio(claseDelante)) {
            terminarSesion()
            return
        }
        if (!AnunciosConocidos.esAnuncio(claseDelante)) {
            terminarSesion()
            return
        }

        val raiz = ventana.root
        val boton = if (raiz != null) buscarBotonCerrar(raiz) else null
        if (boton != null) {
            if (pulsar(boton)) cortina.ponerEstado("Pulsando cerrar…")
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
            for (i in 0 until n.childCount) n.getChild(i)?.let { cola.add(it) }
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

    // ---------- Fin del anuncio ----------

    private fun terminarSesion() {
        val s = sesion ?: return
        sesion = null
        handler.removeCallbacks(pasoCierre)
        handler.removeCallbacks(pasoMuestreo)

        if (s.decision == Decision.ANALIZANDO) {
            // Se cerró antes de decidir (lo cerraste tú o el juego).
            s.decision = Decision.PERMITIR
            s.motivo = "se cerró mientras se analizaba"
        }
        guardarHuella(s)

        if (s.decision == Decision.BLOQUEAR) {
            val seg = (SystemClock.elapsedRealtime() - s.inicio) / 1000.0
            Registro.anotar(this, "   ↳ cerrado en ${"%.1f".format(seg)} s")
            // Si no dijiste nada, damos por hecho que era intrusivo (vale menos que una respuesta tuya).
            if (s.modo == Modo.ELEGIBLES) Aprendizaje.etiquetar(this, s.huellaId, Aprendizaje.Etiqueta.INTRUSIVO, false)
        }
        cortina.ocultar()
        quitarSilencio()

        if (s.modo == Modo.ELEGIBLES && s.dudosa && s.decision == Decision.PERMITIR && Ajustes.preguntar(this)) {
            val id = s.huellaId
            pregunta.mostrar("¿Ese anuncio era de recompensa?") { si ->
                val e = if (si) Aprendizaje.Etiqueta.RECOMPENSA else Aprendizaje.Etiqueta.INTRUSIVO
                Aprendizaje.etiquetar(this, id, e, true)
                Registro.anotar(this, "   ↳ respondiste: ${e.texto.lowercase()}")
            }
        }

        val modo = paqueteDelante?.let { Ajustes.modo(this, it) } ?: Modo.SIN_TOCAR
        mostrarAyudas(modo)
    }

    /** El usuario pulsó "Dejar verlo" en la cortina. */
    private fun dejarVerAMano() {
        val s = sesion
        if (s != null) {
            val antes = s.decision
            s.decision = Decision.PERMITIR
            s.dudosa = false
            etiquetar(s, Aprendizaje.Etiqueta.RECOMPENSA, true)
            if (antes == Decision.ANALIZANDO) Estadisticas.contar(this, tapado = false)
            Registro.anotar(this, "   ↳ ✅ lo dejaste ver a mano (${s.red}, ${AnunciosConocidos.nombreCorto(s.clase)})")
        }
        handler.removeCallbacks(pasoCierre)
        cortina.ocultar()
        quitarSilencio()
    }

    /** El usuario pulsó "Cerrarlo ya" mientras se analizaba. */
    private fun cerrarYa() {
        val s = sesion ?: return
        val antes = s.decision
        s.decision = Decision.BLOQUEAR
        s.motivo = "lo cerraste tú"
        etiquetar(s, Aprendizaje.Etiqueta.INTRUSIVO, true)
        if (antes == Decision.ANALIZANDO) Estadisticas.contar(this, tapado = true)
        Registro.anotar(this, "   ↳ 🛡️ pediste cerrarlo (${s.red})")
        cortina.mostrar(s.red, analizando = false)
        silenciar()
        empezarCierre()
    }

    // ---------- Pase ----------

    private val oyentePase: () -> Unit = { handler.post { alCambiarPase() } }
    private val caducarPase = Runnable { alCambiarPase() }

    private fun alCambiarPase() {
        handler.removeCallbacks(caducarPase)
        if (Pase.activa()) handler.postDelayed(caducarPase, Pase.segundosRestantes() * 1000L + 300)
        if (sesion == null) {
            val modo = paqueteDelante?.let { Ajustes.modo(this, it) } ?: Modo.SIN_TOCAR
            mostrarAyudas(modo)
        }
    }

    /** Activa o quita el botón de accesibilidad según la forma de activar el pase elegida. */
    fun aplicarMetodoPase() {
        val usarBoton = Ajustes.metodoPase(this) == "accesibilidad"
        try {
            val info = serviceInfo ?: return
            info.flags = if (usarBoton) {
                info.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_ACCESSIBILITY_BUTTON
            } else {
                info.flags and android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_ACCESSIBILITY_BUTTON.inv()
            }
            serviceInfo = info
            if (usarBoton) {
                accessibilityButtonController.registerAccessibilityButtonCallback(botonAccesibilidad)
            } else {
                accessibilityButtonController.unregisterAccessibilityButtonCallback(botonAccesibilidad)
            }
        } catch (_: Exception) {
        }
        alCambiarPase()
    }

    private val botonAccesibilidad = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) {
            Pase.alternar(this@PorteroService)
            avisarPase()
        }
    }

    /** Llamado al pulsar «Activar pase» en la notificación. */
    fun alActivarPaseDesdeNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        }
        avisarPase()
    }

    private fun avisarPase() {
        val texto = if (Pase.activa()) "🎁 Pase activo: el próximo anuncio se verá (${Pase.segundosRestantes()} s)"
        else "Pase cancelado"
        Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()
        try {
            @Suppress("DEPRECATION")
            val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator
            v?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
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
