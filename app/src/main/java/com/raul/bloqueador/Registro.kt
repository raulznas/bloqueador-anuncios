package com.raul.bloqueador

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Registro sencillo en un archivo de texto: una línea por suceso, como máximo 400. */
object Registro {
    private const val MAXIMO = 400
    private val formato = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())
    private val lineas = ArrayDeque<String>()
    private var cargado = false

    private fun archivo(c: Context) = File(c.applicationContext.filesDir, "registro.txt")

    @Synchronized
    private fun cargar(c: Context) {
        if (cargado) return
        cargado = true
        val f = archivo(c)
        if (f.exists()) {
            try {
                f.readLines().takeLast(MAXIMO).forEach { lineas.addLast(it) }
            } catch (_: Exception) {
            }
        }
    }

    @Synchronized
    fun anotar(c: Context, texto: String) {
        cargar(c)
        lineas.addLast("${formato.format(Date())}  $texto")
        while (lineas.size > MAXIMO) lineas.removeFirst()
        try {
            archivo(c).writeText(lineas.joinToString("\n"))
        } catch (_: Exception) {
        }
    }

    /** Lo más reciente primero. */
    @Synchronized
    fun leer(c: Context): List<String> {
        cargar(c)
        return lineas.reversed()
    }

    @Synchronized
    fun borrar(c: Context) {
        lineas.clear()
        cargado = true
        archivo(c).delete()
    }
}
