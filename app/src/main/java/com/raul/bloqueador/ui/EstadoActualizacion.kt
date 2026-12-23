package com.raul.bloqueador.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.raul.bloqueador.Actualizador

/** Estado de la búsqueda e instalación de actualizaciones, observable desde Compose. */
class EstadoActualizacion(private val c: Context) {

    sealed interface Estado {
        data object Nada : Estado
        data object Buscando : Estado
        data object AlDia : Estado
        data class Disponible(val v: Actualizador.Version) : Estado
        data class FaltaPermiso(val v: Actualizador.Version) : Estado
        data class Descargando(val progreso: Int) : Estado
        data object Instalando : Estado
        data class Error(val mensaje: String) : Estado
    }

    var estado by mutableStateOf<Estado>(Estado.Nada)
        private set

    private val handler = Handler(Looper.getMainLooper())

    fun comprobarSiToca() {
        val prefs = c.getSharedPreferences("actualizador", Context.MODE_PRIVATE)
        val ultima = prefs.getLong("ultima_busqueda", 0L)
        if (System.currentTimeMillis() - ultima > 6 * 3600 * 1000L) {
            prefs.edit().putLong("ultima_busqueda", System.currentTimeMillis()).apply()
            comprobar(manual = false)
        }
    }

    fun comprobar(manual: Boolean) {
        if (estado is Estado.Buscando || estado is Estado.Descargando || estado is Estado.Instalando) return
        if (manual) estado = Estado.Buscando
        Thread {
            try {
                val v = Actualizador.buscarUltima()
                val actual = Actualizador.versionActual(c)
                handler.post {
                    estado = when {
                        v.numero > actual -> Estado.Disponible(v)
                        manual -> Estado.AlDia
                        else -> Estado.Nada
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    estado = if (manual) Estado.Error("No se pudo comprobar: ${e.message}") else Estado.Nada
                }
            }
        }.start()
    }

    fun actualizar(v: Actualizador.Version) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !c.packageManager.canRequestPackageInstalls()) {
            estado = Estado.FaltaPermiso(v)
            return
        }
        estado = Estado.Descargando(0)
        Thread {
            try {
                val apk = Actualizador.descargar(c, v) { p -> handler.post { estado = Estado.Descargando(p) } }
                handler.post { estado = Estado.Instalando }
                Actualizador.instalar(c, apk)
                handler.postDelayed({ if (estado is Estado.Instalando) estado = Estado.Nada }, 4000)
            } catch (e: Exception) {
                handler.post { estado = Estado.Error("Error al actualizar: ${e.message}") }
            }
        }.start()
    }

    fun abrirPermiso() {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
        estado = Estado.Nada
    }

    fun cerrar() {
        estado = Estado.Nada
    }
}

@Composable
fun DialogosActualizacion(a: EstadoActualizacion) {
    when (val e = a.estado) {
        EstadoActualizacion.Estado.Nada -> {}
        EstadoActualizacion.Estado.Buscando -> AlertDialog(
            onDismissRequest = { a.cerrar() },
            confirmButton = {},
            title = { Text("Buscando actualizaciones") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Text("Comprobando en GitHub…")
                }
            },
        )
        EstadoActualizacion.Estado.AlDia -> AlertDialog(
            onDismissRequest = { a.cerrar() },
            confirmButton = { TextButton(onClick = { a.cerrar() }) { Text("Vale") } },
            title = { Text("Todo al día") },
            text = { Text("Ya tienes la última versión de AdPass.") },
        )
        is EstadoActualizacion.Estado.Disponible -> AlertDialog(
            onDismissRequest = { a.cerrar() },
            confirmButton = { TextButton(onClick = { a.actualizar(e.v) }) { Text("Actualizar") } },
            dismissButton = { TextButton(onClick = { a.cerrar() }) { Text("Ahora no") } },
            title = { Text("Versión nueva disponible") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(e.v.nombre)
                    if (e.v.notas.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(e.v.notas)
                    }
                }
            },
        )
        is EstadoActualizacion.Estado.FaltaPermiso -> AlertDialog(
            onDismissRequest = { a.cerrar() },
            confirmButton = { TextButton(onClick = { a.abrirPermiso() }) { Text("Abrir ajustes") } },
            dismissButton = { TextButton(onClick = { a.cerrar() }) { Text("Cancelar") } },
            title = { Text("Falta un permiso") },
            text = { Text("Para actualizarse sola, AdPass necesita permiso para instalar apps. Actívalo en la pantalla que se abre y vuelve a buscar actualizaciones.") },
        )
        is EstadoActualizacion.Estado.Descargando -> AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Descargando") },
            text = {
                Column {
                    LinearProgressIndicator(
                        progress = { e.progreso / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("${e.progreso} %")
                }
            },
        )
        EstadoActualizacion.Estado.Instalando -> AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Instalando") },
            text = { Text("Si Android te pide confirmar, pulsa «Actualizar». La app se cerrará y se volverá a abrir con la versión nueva.") },
        )
        is EstadoActualizacion.Estado.Error -> AlertDialog(
            onDismissRequest = { a.cerrar() },
            confirmButton = { TextButton(onClick = { a.cerrar() }) { Text("Vale") } },
            title = { Text("Algo ha fallado") },
            text = { Text(e.mensaje) },
        )
    }
}
