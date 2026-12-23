package com.raul.bloqueador.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
fun PantallaGuia() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "AdPass decide, juego a juego, qué anuncios ves. No bloquea internet: deja que los anuncios se " +
                "descarguen y actúa justo cuando se van a mostrar. Por eso nunca hace falta reiniciar el juego " +
                "y las ofertas de revivir o duplicar siguen funcionando.",
            style = MaterialTheme.typography.bodyLarge,
        )

        Seccion(Icons.Outlined.Tune, "Los tres modos") {
            Punto("Sin tocar", "AdPass no hace nada con esa app.")
            Punto("Sin anuncios", "Para juegos sin recompensas: todos los anuncios se tapan, se silencian y se cierran.")
            Punto(
                "Elegibles",
                "Los anuncios que salen solos (al acabar un nivel, etc.) se tapan y se cierran. " +
                    "Los que tú pides para conseguir una recompensa se dejan ver.",
            )
        }

        Seccion(Icons.Outlined.Policy, "El Portero") {
            Parrafo(
                "Es el servicio de accesibilidad de AdPass. Vigila qué pantalla abre cada juego y reconoce las " +
                    "pantallas de anuncio de unas 35 redes (AdMob, Unity, AppLovin, ironSource, Mintegral, Pangle…)."
            )
            Parrafo("Nunca cierra el juego: solo actúa mientras lo que hay delante es el anuncio.")
        }

        Seccion(Icons.Outlined.VisibilityOff, "La cortina") {
            Parrafo(
                "Cuando un anuncio no debe verse, AdPass lo tapa con una pantalla negra, quita el sonido y pulsa " +
                    "su botón de cerrar (o «atrás») en cuanto se puede. Vuelves al juego en el mismo punto."
            )
            Parrafo("Si tapa uno que sí querías ver, pulsa «Dejar verlo» en la cortina.")
        }

        Seccion(Icons.Outlined.CardGiftcard, "La ficha (modo Elegibles)") {
            Parrafo("Sirve para decir «el próximo anuncio lo quiero ver». Hay dos formas de activarla:")
            Punto("Burbuja 🎁", "Aparece flotando en los juegos en modo Elegibles. Se puede arrastrar.")
            Punto("Botón «Ficha»", "En los ajustes rápidos (desliza desde arriba).")
            Parrafo(
                "Tócala JUSTO ANTES de pulsar el botón de recompensa del juego (revivir, x2, monedas gratis…). " +
                    "Se pone verde con una cuenta atrás y el siguiente anuncio se deja ver."
            )
            Parrafo(
                "Además, si un anuncio por su nombre interno parece de recompensa, se deja pasar aunque no tengas " +
                    "ficha (lo puedes desactivar en Ajustes)."
            )
        }

        Seccion(Icons.Outlined.Lightbulb, "Consejos") {
            Punto("Registro", "Ahí se apunta cada anuncio que se detecta y lo que se hizo. Si algo falla, compártelo.")
            Punto("Ajuste restringido", "Si Android no deja activar el Portero: información de la app → ⋮ → «Permitir ajustes restringidos».")
            Punto("Play Protect", "Puede avisar porque AdPass usa accesibilidad. La app es tuya y su código es público.")
        }

        Seccion(Icons.Outlined.AutoAwesome, "Lo que viene") {
            Punto("Detector de botón", "Reconocer en pantalla los botones de recompensa (▶️, x2, «Gratis») y activar la ficha solo.")
            Punto("Aprendizaje", "Aprender la «huella» de los anuncios de cada juego para distinguir los de recompensa sin ficha.")
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Seccion(icono: ImageVector, titulo: String, contenido: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(titulo, style = MaterialTheme.typography.titleMedium)
            }
            contenido()
        }
    }
}

@Composable
private fun Parrafo(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Punto(titulo: String, texto: String) {
    Column {
        Text(titulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}
