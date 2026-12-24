package com.raul.bloqueador.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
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
import com.raul.bloqueador.Aprendizaje
import com.raul.bloqueador.NotificacionPase
import com.raul.bloqueador.PorteroService
import kotlin.math.roundToInt

@Composable
fun PantallaAjustes(tema: String, alCambiarTema: (String) -> Unit, buscarActualizaciones: () -> Unit) {
    val c = LocalContext.current
    var metodo by remember { mutableStateOf(Ajustes.metodoPase(c)) }
    var permisoNotis by remember { mutableStateOf(NotificacionPase.permitida(c)) }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permisoNotis = it }
    var dudaDejar by remember { mutableStateOf(Ajustes.dudaDejar(c)) }
    var preguntar by remember { mutableStateOf(Ajustes.preguntar(c)) }
    var confirmarBorrar by remember { mutableStateOf(false) }
    var silenciar by remember { mutableStateOf(Ajustes.silenciar(c)) }
    var duracion by remember { mutableFloatStateOf(Ajustes.duracionPase(c).toFloat()) }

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
        Cabecera("Reconocimiento automático")
        Interruptor(
            titulo = "Si duda, dejar ver el anuncio",
            texto = "Cuando AdPass no tiene claro si un anuncio es de recompensa, lo deja ver (así no pierdes un revivir). Si lo desactivas, lo cierra.",
            activo = dudaDejar,
        ) { dudaDejar = it; Ajustes.ponerDudaDejar(c, it) }
        Interruptor(
            titulo = "Preguntarme después de los dudosos",
            texto = "Tras un anuncio dudoso sale «¿Era de recompensa? Sí / No». Cada respuesta le enseña.",
            activo = preguntar,
        ) { preguntar = it; Ajustes.ponerPreguntar(c, it) }
        ListItem(
            headlineContent = { Text("Borrar lo aprendido") },
            supportingContent = { Text("Empieza de cero el aprendizaje de todos los juegos.") },
            leadingContent = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
            modifier = Modifier.clickable { confirmarBorrar = true },
        )

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Cabecera("Pase de recompensa (plan B)")
        Text(
            "El pase dice «el próximo anuncio lo quiero ver». Úsalo si AdPass aún no conoce un juego. Elige cómo activarlo:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        listOf(
            Triple("notificacion", "Notificación", "Un botón «Activar pase» en la notificación de AdPass mientras juegas."),
            Triple("accesibilidad", "Botón de accesibilidad", "El botón flotante o el gesto de accesibilidad de Android."),
            Triple("rapidos", "Ajustes rápidos", "Próximamente."),
        ).forEach { (clave, nombre, desc) ->
            val disponible = clave != "rapidos"
            ListItem(
                headlineContent = { Text(nombre) },
                supportingContent = { Text(desc) },
                leadingContent = { RadioButton(selected = metodo == clave, onClick = null, enabled = disponible) },
                modifier = Modifier.selectable(
                    selected = metodo == clave,
                    enabled = disponible,
                    role = Role.RadioButton,
                    onClick = {
                        metodo = clave
                        Ajustes.ponerMetodoPase(c, clave)
                        PorteroService.instancia?.aplicarMetodoPase()
                        if (clave == "notificacion" && !NotificacionPase.permitida(c) && Build.VERSION.SDK_INT >= 33) {
                            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                ),
            )
        }
        if (metodo == "notificacion" && !permisoNotis) {
            ListItem(
                headlineContent = { Text("Falta permitir las notificaciones") },
                supportingContent = { Text("Toca aquí para permitirlas; si no, no verás el botón.") },
                leadingContent = { Icon(Icons.Outlined.NotificationsOff, contentDescription = null) },
                modifier = Modifier.clickable {
                    if (Build.VERSION.SDK_INT >= 33) pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            )
        }
        if (metodo == "notificacion" && permisoNotis) {
            ListItem(
                headlineContent = { Text("Probar la notificación") },
                supportingContent = { Text("Muestra ahora la notificación del pase para comprobar que se ve.") },
                leadingContent = { Icon(Icons.Outlined.NotificationsActive, contentDescription = null) },
                modifier = Modifier.clickable {
                    val fallo = NotificacionPase.mostrar(c, c.packageName, "prueba")
                    Toast.makeText(
                        c,
                        if (fallo == null) "Notificación enviada: baja la cortinilla" else "No se pudo: $fallo",
                        Toast.LENGTH_LONG,
                    ).show()
                },
            )
        }
        if (metodo == "accesibilidad") {
            ListItem(
                headlineContent = { Text("Configurar el acceso directo") },
                supportingContent = {
                    Text("En Accesibilidad → AdPass → «Acceso directo a AdPass», elige el botón flotante o el gesto. Al usarlo dentro de un juego se activa el pase.")
                },
                leadingContent = { Icon(Icons.Outlined.TouchApp, contentDescription = null) },
                modifier = Modifier.clickable { abrirAccesibilidad(c) },
            )
        }
        ListItem(
            headlineContent = { Text("Duración del pase: ${duracion.roundToInt()} s") },
            supportingContent = {
                Column {
                    Text("Tiempo que tienes para pulsar el botón de recompensa del juego después de activar el pase.")
                    Slider(
                        value = duracion,
                        onValueChange = { duracion = it },
                        onValueChangeFinished = { Ajustes.ponerDuracionPase(c, duracion.roundToInt()) },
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

    if (confirmarBorrar) {
        AlertDialog(
            onDismissRequest = { confirmarBorrar = false },
            confirmButton = {
                TextButton(onClick = {
                    Aprendizaje.borrarTodo(c)
                    confirmarBorrar = false
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") } },
            title = { Text("¿Borrar lo aprendido?") },
            text = { Text("AdPass olvidará todo lo que ha aprendido de tus juegos. No se puede deshacer.") },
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
