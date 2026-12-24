package com.raul.bloqueador.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.raul.bloqueador.Aprendizaje
import com.raul.bloqueador.Registro
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val nombresApps = HashMap<String, String>()

fun nombreApp(c: Context, paquete: String): String = nombresApps.getOrPut(paquete) {
    try {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(paquete, 0)).toString()
    } catch (_: Exception) {
        paquete
    }
}

@Composable
fun PantallaRegistro() {
    var pestana by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = pestana) {
            Tab(selected = pestana == 0, onClick = { pestana = 0 }, text = { Text("Anuncios") })
            Tab(selected = pestana == 1, onClick = { pestana = 1 }, text = { Text("Sucesos") })
        }
        if (pestana == 0) ListaHuellas() else ListaSucesos()
    }
}

@Composable
private fun ListaHuellas() {
    val c = LocalContext.current
    var huellas by remember { mutableStateOf(Aprendizaje.recientes(c)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { huellas = Aprendizaje.recientes(c) }
    val formato = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    if (huellas.isEmpty()) {
        Text(
            "Aquí aparecerán los anuncios de los juegos en modo «Elegibles». Si AdPass se equivoca con alguno, " +
                "corrígelo tocando «De recompensa» o «Intrusivo»: así aprende.",
            modifier = Modifier.padding(24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                "Corrige los que estén mal: cada corrección enseña a AdPass a distinguir los anuncios de ese juego.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(huellas, key = { it.id }) { h ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            nombreApp(c, h.paquete),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            formato.format(Date(h.id)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "${if (h.dejado) "✅ Dejado ver" else "🛡️ Tapado"} · ${h.red} · ${(h.probabilidad * 100).roundToInt()} % recompensa",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        h.motivo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Aprendizaje.Etiqueta.entries.forEach { e ->
                            FilterChip(
                                selected = h.etiqueta == e,
                                onClick = {
                                    val nueva = if (h.etiqueta == e && h.explicita) null else e
                                    Aprendizaje.etiquetar(c, h.id, nueva, explicita = true)
                                    huellas = Aprendizaje.recientes(c)
                                },
                                label = { Text(e.texto) },
                            )
                        }
                        if (h.etiqueta != null && !h.explicita) {
                            Text("(supuesto)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListaSucesos() {
    val c = LocalContext.current
    var lineas by remember { mutableStateOf(Registro.leer(c)) }
    var confirmarBorrado by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { lineas = Registro.leer(c) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, Registro.leer(c).joinToString("\n"))
                    }
                    c.startActivity(Intent.createChooser(i, "Compartir registro"))
                },
                enabled = lineas.isNotEmpty(),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Compartir")
            }
            OutlinedButton(onClick = { confirmarBorrado = true }, enabled = lineas.isNotEmpty()) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Borrar")
            }
        }

        if (lineas.isEmpty()) {
            Text(
                "Todavía no hay nada. Juega un rato a un juego en modo «Sin anuncios» o «Elegibles» y vuelve aquí.",
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(lineas) { linea ->
                val hora = linea.take(14)
                val texto = linea.drop(14).trim()
                val esDetalle = texto.startsWith("↳")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (esDetalle) 24.dp else 0.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (esDetalle) MaterialTheme.colorScheme.surfaceContainerLow
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(hora, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(texto, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            confirmButton = {
                TextButton(onClick = {
                    Registro.borrar(c)
                    lineas = emptyList()
                    confirmarBorrado = false
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrado = false }) { Text("Cancelar") } },
            title = { Text("¿Borrar los sucesos?") },
            text = { Text("Se borrará la lista de sucesos. Lo aprendido no se borra.") },
        )
    }
}
