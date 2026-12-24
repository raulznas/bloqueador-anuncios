package com.raul.bloqueador.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.GppBad
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.raul.bloqueador.Ajustes
import com.raul.bloqueador.Aprendizaje
import com.raul.bloqueador.Estadisticas
import com.raul.bloqueador.NotificacionPase
import com.raul.bloqueador.PorteroService

fun porteroActivado(c: Context): Boolean {
    val activados = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    return PorteroService.activo || activados.contains("${c.packageName}/")
}

/** Activado en los ajustes de Android pero el servicio no está funcionando (p. ej. tras actualizar). */
fun porteroAtascado(c: Context): Boolean = porteroActivado(c) && !PorteroService.activo

@Composable
fun PantallaInicio(irA: (Destino) -> Unit) {
    val c = LocalContext.current
    var activo by remember { mutableStateOf(porteroActivado(c)) }
    var atascado by remember { mutableStateOf(porteroAtascado(c)) }
    var vigiladas by remember { mutableIntStateOf(Ajustes.appsVigiladas(c)) }
    var tapadosHoy by remember { mutableIntStateOf(Estadisticas.tapadosHoy(c)) }
    var dejadosHoy by remember { mutableIntStateOf(Estadisticas.dejadosHoy(c)) }
    var permisoNotis by remember { mutableStateOf(NotificacionPase.permitida(c)) }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permisoNotis = it }
    var aprendido by remember { mutableStateOf(Aprendizaje.ejemplosPorJuego(c)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        activo = porteroActivado(c)
        atascado = porteroAtascado(c)
        vigiladas = Ajustes.appsVigiladas(c)
        tapadosHoy = Estadisticas.tapadosHoy(c)
        dejadosHoy = Estadisticas.dejadosHoy(c)
        aprendido = Aprendizaje.ejemplosPorJuego(c)
        permisoNotis = NotificacionPase.permitida(c)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TarjetaEstado(activo, atascado)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Cifra("Tapados hoy", tapadosHoy, Modifier.weight(1f))
            Cifra("Dejados ver hoy", dejadosHoy, Modifier.weight(1f))
            Cifra("Apps vigiladas", vigiladas, Modifier.weight(1f))
        }

        TarjetaAprendizaje(aprendido)

        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Primeros pasos", style = MaterialTheme.typography.titleMedium)
                Paso(
                    hecho = activo && !atascado,
                    titulo = "Activa el Portero",
                    texto = "Es lo que detecta los anuncios. Se activa en los ajustes de accesibilidad.",
                    accion = if (!activo || atascado) "Activar" else null,
                    alPulsar = { abrirAccesibilidad(c) },
                )
                Paso(
                    hecho = vigiladas > 0,
                    titulo = "Elige tus juegos",
                    texto = "Pon cada juego en «Sin anuncios» o «Elegibles».",
                    accion = "Elegir",
                    alPulsar = { irA(Destino.APPS) },
                )
                Paso(
                    hecho = permisoNotis,
                    titulo = "Permite las notificaciones",
                    texto = "Para el botón «Activar pase» mientras juegas, por si AdPass aún no conoce un juego.",
                    accion = if (!permisoNotis && Build.VERSION.SDK_INT >= 33) "Permitir" else null,
                    alPulsar = { pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
                Paso(
                    hecho = false,
                    titulo = "Lee cómo funciona",
                    texto = "Dos minutos para entender los modos, el reconocimiento y el pase.",
                    accion = "Leer",
                    alPulsar = { irA(Destino.GUIA) },
                )
            }
        }
    }
}

@Composable
private fun TarjetaEstado(activoAjustes: Boolean, atascado: Boolean) {
    val activo = activoAjustes && !atascado
    val c = LocalContext.current
    val colores = if (activo) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    } else {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
    Card(Modifier.fillMaxWidth(), colors = colores) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (activo) Icons.Outlined.VerifiedUser else Icons.Outlined.GppBad,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        when {
                            activo -> "AdPass está protegiendo"
                            atascado -> "El Portero no responde"
                            else -> "AdPass está apagado"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        when {
                            activo -> "El Portero vigila los juegos que has elegido."
                            atascado -> "Está activado en Android pero no está funcionando. Suele pasar tras actualizar: desactívalo y vuelve a activarlo."
                            else -> "Activa el Portero para que AdPass pueda actuar."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (!activo) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = { abrirAccesibilidad(c) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (atascado) "Abrir Accesibilidad" else "Activar el Portero")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Si Android dice «ajuste restringido»: abre la información de la app, pulsa el menú ⋮ " +
                        "y elige «Permitir ajustes restringidos». Luego vuelve a intentarlo.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = {
                    c.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))
                    )
                }) { Text("Abrir información de la app") }
            }
        }
    }
}

@Composable
private fun TarjetaAprendizaje(aprendido: Map<String, Int>) {
    val c = LocalContext.current
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text("Aprendizaje", style = MaterialTheme.typography.titleMedium)
            }
            if (aprendido.isEmpty()) {
                Text(
                    "AdPass aprende de cada anuncio de tus juegos en modo «Elegibles». Al principio, si duda, " +
                        "te deja ver el anuncio y te pregunta si era de recompensa. Con unas cuantas partidas ya decide solo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                aprendido.entries.sortedByDescending { it.value }.take(6).forEach { (paquete, n) ->
                    val listo = n >= Aprendizaje.EJEMPLOS_SUFICIENTES
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(nombreApp(c, paquete), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(
                                if (listo) "Ya decide solo" else "Aprendiendo",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (listo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (n.toFloat() / Aprendizaje.EJEMPLOS_SUFICIENTES).coerceAtMost(1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                        Text(
                            "$n ${if (n == 1) "ejemplo" else "ejemplos"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Cifra(titulo: String, valor: Int, modifier: Modifier = Modifier) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(valor.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(titulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Paso(hecho: Boolean, titulo: String, texto: String, accion: String?, alPulsar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (hecho) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
            contentDescription = null,
            tint = if (hecho) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (accion != null) {
            Spacer(Modifier.width(8.dp))
            if (hecho) {
                OutlinedButton(onClick = alPulsar) { Text(accion) }
            } else {
                FilledTonalButton(onClick = alPulsar) { Text(accion) }
            }
        }
    }
}

fun abrirAccesibilidad(c: Context) {
    c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
}
