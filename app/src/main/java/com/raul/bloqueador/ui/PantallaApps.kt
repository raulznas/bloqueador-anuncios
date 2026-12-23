package com.raul.bloqueador.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.raul.bloqueador.Ajustes
import com.raul.bloqueador.Modo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AppInstalada(val paquete: String, val nombre: String, val icono: ImageBitmap?)

@Composable
fun PantallaApps() {
    val c = LocalContext.current
    val apps by produceState<List<AppInstalada>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            val pm = c.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .filter { it.first != c.packageName }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
                .map { (paquete, nombre) ->
                    val icono = try {
                        pm.getApplicationIcon(paquete).toBitmap(96, 96).asImageBitmap()
                    } catch (_: Exception) {
                        null
                    }
                    AppInstalada(paquete, nombre, icono)
                }
        }
    }

    var busqueda by remember { mutableStateOf("") }
    var soloVigiladas by remember { mutableStateOf(false) }
    var cambios by remember { mutableIntStateOf(0) }
    var elegida by remember { mutableStateOf<AppInstalada?>(null) }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = busqueda,
            onValueChange = { busqueda = it },
            placeholder = { Text("Buscar app o juego") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !soloVigiladas, onClick = { soloVigiladas = false }, label = { Text("Todas") })
            FilterChip(selected = soloVigiladas, onClick = { soloVigiladas = true }, label = { Text("Vigiladas") })
        }

        val lista = apps
        if (lista == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            ListaApps(lista, busqueda, soloVigiladas, cambios) { elegida = it }
        }
    }

    elegida?.let { app ->
        DialogoModo(
            nombre = app.nombre,
            actual = Ajustes.modo(c, app.paquete),
            alElegir = {
                Ajustes.ponerModo(c, app.paquete, it)
                cambios++
                elegida = null
            },
            alCerrar = { elegida = null },
        )
    }
}


@Composable
private fun ListaApps(
    lista: List<AppInstalada>,
    busqueda: String,
    soloVigiladas: Boolean,
    cambios: Int,
    alTocar: (AppInstalada) -> Unit,
) {
    val c = LocalContext.current

        // "cambios" fuerza a recalcular cuando eliges un modo.
        val filtro = busqueda.trim().lowercase()
        val visibles = remember(lista, filtro, soloVigiladas, cambios) {
            lista.filter { a ->
                (filtro.isEmpty() || a.nombre.lowercase().contains(filtro) || a.paquete.contains(filtro)) &&
                    (!soloVigiladas || Ajustes.modo(c, a.paquete) != Modo.SIN_TOCAR)
            }.sortedBy { if (Ajustes.modo(c, it.paquete) == Modo.SIN_TOCAR) 1 else 0 }
        }

        if (visibles.isEmpty()) {
            Text(
                if (soloVigiladas) "Todavía no vigilas ninguna app. Toca «Todas» y elige tus juegos." else "No hay apps que coincidan.",
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(Modifier.fillMaxSize()) {
            items(visibles, key = { it.paquete }) { app ->
                val modo = remember(app.paquete, cambios) { Ajustes.modo(c, app.paquete) }
                ListItem(
                    headlineContent = { Text(app.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Text(app.paquete, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    },
                    leadingContent = {
                        if (app.icono != null) {
                            Image(app.icono, contentDescription = null, modifier = Modifier.size(40.dp))
                        } else {
                            Spacer(Modifier.size(40.dp))
                        }
                    },
                    trailingContent = { EtiquetaModo(modo) },
                    modifier = Modifier.clickable { alTocar(app) },
                )
            }
        }
    }

@Composable
fun EtiquetaModo(modo: Modo) {
    val (fondo, texto) = when (modo) {
        Modo.SIN_TOCAR -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        Modo.SIN_ANUNCIOS -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        Modo.ELEGIBLES -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(color = fondo, contentColor = texto, shape = RoundedCornerShape(8.dp)) {
        Text(
            modo.titulo,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun DialogoModo(nombre: String, actual: Modo, alElegir: (Modo) -> Unit, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } },
        title = { Text(nombre) },
        text = {
            Column {
                Modo.entries.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = m == actual, onClick = { alElegir(m) }, role = Role.RadioButton)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = m == actual, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(m.titulo, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                m.explicacion,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
    )
}
