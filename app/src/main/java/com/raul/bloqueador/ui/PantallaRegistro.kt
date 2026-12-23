package com.raul.bloqueador.ui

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.raul.bloqueador.Registro

@Composable
fun PantallaRegistro() {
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
                "Todavía no hay nada. Juega un rato a un juego en modo «Sin anuncios» o «Elegibles» y vuelve aquí: " +
                    "verás cada anuncio que AdPass ha detectado y qué ha hecho con él.",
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
            title = { Text("¿Borrar el registro?") },
            text = { Text("Se borrarán todas las anotaciones. No se puede deshacer.") },
        )
    }
}
