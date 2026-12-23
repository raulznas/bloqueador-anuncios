package com.raul.bloqueador.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.raul.bloqueador.Actualizador
import com.raul.bloqueador.Ajustes
import kotlin.math.roundToInt

@Composable
fun PantallaAjustes(tema: String, alCambiarTema: (String) -> Unit, buscarActualizaciones: () -> Unit) {
    val c = LocalContext.current
    var burbuja by remember { mutableStateOf(Ajustes.burbuja(c)) }
    var autoRecompensa by remember { mutableStateOf(Ajustes.autoRecompensa(c)) }
    var silenciar by remember { mutableStateOf(Ajustes.silenciar(c)) }
    var duracion by remember { mutableFloatStateOf(Ajustes.duracionFicha(c).toFloat()) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Cabecera("Apariencia")
        listOf("sistema" to "Predeterminado del sistema", "claro" to "Claro", "oscuro" to "Oscuro").forEach { (clave, nombre) ->
            ListItem(
                headlineContent = { Text(nombre) },
                leadingContent = { RadioButton(selected = tema == clave, onClick = null) },
                modifier = Modifier.selectable(selected = tema == clave, onClick = { alCambiarTema(clave) }, role = Role.RadioButton),
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Cabecera("Modo Elegibles")
        Interruptor(
            titulo = "Burbuja de ficha",
            texto = "Muestra la burbuja 🎁 flotando en los juegos en modo Elegibles.",
            activo = burbuja,
        ) { burbuja = it; Ajustes.ponerBurbuja(c, it) }
        Interruptor(
            titulo = "Dejar pasar los que parecen de recompensa",
            texto = "Si el nombre interno del anuncio indica que es de recompensa, se deja ver aunque no tengas ficha.",
            activo = autoRecompensa,
        ) { autoRecompensa = it; Ajustes.ponerAutoRecompensa(c, it) }
        ListItem(
            headlineContent = { Text("Duración de la ficha: ${duracion.roundToInt()} s") },
            supportingContent = {
                Column {
                    Text("Tiempo que tienes para pulsar el botón de recompensa después de activar la ficha.")
                    Slider(
                        value = duracion,
                        onValueChange = { duracion = it },
                        onValueChangeFinished = { Ajustes.ponerDuracionFicha(c, duracion.roundToInt()) },
                        valueRange = 15f..90f,
                        steps = 4,
                    )
                }
            },
        )

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Cabecera("Cortina")
        Interruptor(
            titulo = "Silenciar los anuncios tapados",
            texto = "Quita el sonido mientras la cortina tapa un anuncio y lo devuelve al cerrarlo.",
            activo = silenciar,
        ) { silenciar = it; Ajustes.ponerSilenciar(c, it) }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Cabecera("Acerca de")
        ListItem(
            headlineContent = { Text("Buscar actualizaciones") },
            supportingContent = { Text("Versión ${Actualizador.nombreVersionActual(c)} · en desarrollo") },
            leadingContent = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
            modifier = Modifier.clickable { buscarActualizaciones() },
        )
        ListItem(
            headlineContent = { Text("Código fuente") },
            supportingContent = { Text("github.com/raulznas/bloqueador-anuncios") },
            leadingContent = { Icon(Icons.Outlined.Code, contentDescription = null) },
            modifier = Modifier.clickable {
                c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/raulznas/bloqueador-anuncios")))
            },
        )
    }
}

@Composable
private fun Cabecera(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun Interruptor(titulo: String, texto: String, activo: Boolean, alCambiar: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(titulo) },
        supportingContent = { Text(texto) },
        trailingContent = { Switch(checked = activo, onCheckedChange = null) },
        modifier = Modifier.selectable(selected = activo, onClick = { alCambiar(!activo) }, role = Role.Switch),
    )
}
