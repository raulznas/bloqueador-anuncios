package com.raul.bloqueador

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.exp
import kotlin.math.ln

/**
 * Aprendizaje por juego.
 *
 * Cada anuncio deja una "huella": un conjunto de rasgos (red, pantalla, palabras que
 * aparecen en el anuncio, si tocaste la pantalla justo antes, tiempo desde el anuncio
 * anterior...). Cuando sabemos qué era (usaste la ficha, pulsaste "Dejar verlo",
 * respondiste a la pregunta o lo corregiste en el registro) la huella queda etiquetada.
 *
 * Con las huellas etiquetadas se calcula, para cada anuncio nuevo, la probabilidad
 * de que sea de recompensa (un clasificador bayesiano sencillo, por juego y con un
 * poco de peso de lo aprendido en los demás juegos), sumado a unas reglas básicas
 * que funcionan desde el primer día.
 */
object Aprendizaje {

    enum class Etiqueta(val clave: String, val texto: String) {
        RECOMPENSA("recompensa", "De recompensa"),
        INTRUSIVO("intrusivo", "Intrusivo");

        companion object {
            fun de(clave: String?): Etiqueta? = entries.firstOrNull { it.clave == clave }
        }
    }

    data class Huella(
        val id: Long,
        val paquete: String,
        val red: String,
        val clase: String,
        val rasgos: List<String>,
        val dejado: Boolean,
        val motivo: String,
        val probabilidad: Double,
        val etiqueta: Etiqueta?,
        val explicita: Boolean,
    )

    data class Prediccion(val probabilidad: Double, val ejemplosJuego: Int) {
        val confianza: Confianza
            get() = when {
                probabilidad >= UMBRAL_RECOMPENSA -> Confianza.RECOMPENSA
                probabilidad <= UMBRAL_INTRUSIVO -> Confianza.INTRUSIVO
                else -> Confianza.DUDA
            }
    }

    enum class Confianza { RECOMPENSA, INTRUSIVO, DUDA }

    const val UMBRAL_RECOMPENSA = 0.70
    const val UMBRAL_INTRUSIVO = 0.30
    private const val MAXIMO = 600
    private const val PESO_GLOBAL = 0.3
    private const val PESO_IMPLICITA = 0.5

    /** Ejemplos etiquetados a partir de los que consideramos que un juego "ya está aprendido". */
    const val EJEMPLOS_SUFICIENTES = 6

    private var cache: MutableList<Huella>? = null

    private fun archivo(c: Context) = File(c.applicationContext.filesDir, "huellas.json")

    // ---------- Reglas básicas (funcionan sin datos) ----------

    private val reglas = mapOf(
        "kw:recompensa" to 2.5,
        "kw:perder" to 1.5,
        "kw:cuentaatras" to 0.4,
        "nombre:recompensa" to 2.0,
        "nombre:intrusivo" to -1.5,
        "toque:no" to -1.2,
        "toque:si" to 0.3,
        "kw:saltar" to -1.0,
    )

    // ---------- Persistencia ----------

    @Synchronized
    private fun cargar(c: Context): MutableList<Huella> {
        cache?.let { return it }
        val lista = mutableListOf<Huella>()
        val f = archivo(c)
        if (f.exists()) {
            try {
                val arr = JSONArray(f.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val rasgos = o.getJSONArray("rasgos")
                    lista.add(
                        Huella(
                            id = o.getLong("id"),
                            paquete = o.getString("paquete"),
                            red = o.optString("red"),
                            clase = o.optString("clase"),
                            rasgos = List(rasgos.length()) { rasgos.getString(it) },
                            dejado = o.optBoolean("dejado"),
                            motivo = o.optString("motivo"),
                            probabilidad = o.optDouble("prob", 0.5),
                            etiqueta = Etiqueta.de(o.optString("etiqueta", "")),
                            explicita = o.optBoolean("explicita"),
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }
        cache = lista
        return lista
    }

    @Synchronized
    private fun guardar(c: Context) {
        val lista = cache ?: return
        while (lista.size > MAXIMO) lista.removeAt(0)
        val arr = JSONArray()
        lista.forEach { h ->
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("paquete", h.paquete)
                put("red", h.red)
                put("clase", h.clase)
                put("rasgos", JSONArray(h.rasgos))
                put("dejado", h.dejado)
                put("motivo", h.motivo)
                put("prob", h.probabilidad)
                put("etiqueta", h.etiqueta?.clave ?: "")
                put("explicita", h.explicita)
            })
        }
        try {
            archivo(c).writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun registrar(c: Context, h: Huella) {
        cargar(c).add(h)
        guardar(c)
    }

    @Synchronized
    fun etiquetar(c: Context, id: Long, etiqueta: Etiqueta?, explicita: Boolean) {
        val lista = cargar(c)
        val i = lista.indexOfFirst { it.id == id }
        if (i < 0) return
        val actual = lista[i]
        // Una etiqueta implícita nunca pisa a una que pusiste tú.
        if (!explicita && actual.explicita && actual.etiqueta != null) return
        lista[i] = actual.copy(etiqueta = etiqueta, explicita = explicita)
        guardar(c)
    }

    @Synchronized
    fun recientes(c: Context, cuantos: Int = 100): List<Huella> = cargar(c).takeLast(cuantos).reversed()

    /** Ejemplos etiquetados por juego. */
    @Synchronized
    fun ejemplosPorJuego(c: Context): Map<String, Int> =
        cargar(c).filter { it.etiqueta != null }.groupingBy { it.paquete }.eachCount()

    @Synchronized
    fun borrarTodo(c: Context) {
        cache = mutableListOf()
        archivo(c).delete()
    }

    // ---------- Predicción ----------

    @Synchronized
    fun predecir(c: Context, paquete: String, rasgos: Collection<String>): Prediccion {
        var logit = rasgos.sumOf { reglas[it] ?: 0.0 }

        val etiquetadas = cargar(c).filter { it.etiqueta != null }
        val delJuego = etiquetadas.filter { it.paquete == paquete }

        // Totales ponderados de cada clase (juego + un poco de los demás juegos).
        var totR = 0.0
        var totI = 0.0
        val cuentaR = HashMap<String, Double>()
        val cuentaI = HashMap<String, Double>()
        for (h in etiquetadas) {
            var peso = if (h.paquete == paquete) 1.0 else PESO_GLOBAL
            if (!h.explicita) peso *= PESO_IMPLICITA
            val esR = h.etiqueta == Etiqueta.RECOMPENSA
            if (esR) totR += peso else totI += peso
            val mapa = if (esR) cuentaR else cuentaI
            for (r in h.rasgos) mapa[r] = (mapa[r] ?: 0.0) + peso
        }

        if (totR + totI >= 1.0) {
            for (r in rasgos) {
                val pR = ((cuentaR[r] ?: 0.0) + 0.5) / (totR + 1.0)
                val pI = ((cuentaI[r] ?: 0.0) + 0.5) / (totI + 1.0)
                logit += ln(pR / pI)
            }
            // Lo habitual en este juego (más recompensas o más intrusivos).
            logit += 0.5 * ln((totR + 0.5) / (totI + 0.5))
        }

        logit = logit.coerceIn(-8.0, 8.0)
        val p = 1.0 / (1.0 + exp(-logit))
        return Prediccion(p, delJuego.size)
    }

    // ---------- Rasgos a partir del texto del anuncio ----------

    private val palabrasRecompensa = listOf(
        "reward", "recompensa", "premio", "prize", "earn", "ganar", "gana ", "unlock", "desbloque",
        "bonus", "granted", "obtén", "obten", "consigue", "claim", "reclama",
    )
    private val palabrasPerder = listOf(
        "lose", "perder", "perderás", "perderas", "forfeit", "are you sure", "¿seguro", "seguro que",
        "won't get", "will not get", "no recibirás", "no recibiras", "close video?", "skip video?",
    )
    private val palabrasSaltar = listOf("skip", "saltar", "omitir")
    private val palabrasInstalar = listOf("install", "instalar", "descargar", "download", "play now", "juega ya", "jugar ahora")
    private val cuentaAtras = Regex("\\b\\d{1,2}\\s?(s|sec|secs|seg|seconds|segundos)\\b")

    fun rasgosDeTexto(texto: String): Set<String> {
        val t = texto.lowercase()
        val r = HashSet<String>()
        if (t.isBlank()) return r
        if (palabrasRecompensa.any { t.contains(it) }) r.add("kw:recompensa")
        if (palabrasPerder.any { t.contains(it) }) r.add("kw:perder")
        if (palabrasSaltar.any { t.contains(it) }) r.add("kw:saltar")
        if (palabrasInstalar.any { t.contains(it) }) r.add("kw:instalar")
        if (cuentaAtras.containsMatchIn(t)) r.add("kw:cuentaatras")
        r.add("texto:si")
        return r
    }

    fun rasgoTiempoAnterior(ms: Long?): String = when {
        ms == null -> "anterior:primero"
        ms < 60_000 -> "anterior:<1min"
        ms < 180_000 -> "anterior:1-3min"
        else -> "anterior:>3min"
    }
}
