@file:OptIn(ExperimentalMaterial3Api::class)

package com.raul.bloqueador.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.raul.bloqueador.Actualizador
import com.raul.bloqueador.Ajustes
import kotlinx.coroutines.launch

enum class Destino(val ruta: String, val titulo: String, val icono: ImageVector) {
    INICIO("inicio", "Inicio", Icons.Outlined.Home),
    APPS("apps", "Apps y juegos", Icons.Outlined.Apps),
    REGISTRO("registro", "Registro", Icons.Outlined.History),
    GUIA("guia", "Cómo funciona", Icons.Outlined.Info),
    AJUSTES("ajustes", "Ajustes", Icons.Outlined.Settings),
}

@Composable
fun AdPassApp() {
    val c = LocalContext.current
    var tema by remember { mutableStateOf(Ajustes.tema(c)) }
    val oscuro = when (tema) {
        "claro" -> false
        "oscuro" -> true
        else -> isSystemInDarkTheme()
    }

    AdPassTema(oscuro) {
        val nav = rememberNavController()
        val cajon = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val actualizador = remember { EstadoActualizacion(c.applicationContext) }
        LaunchedEffect(Unit) { actualizador.comprobarSiToca() }

        val entrada by nav.currentBackStackEntryAsState()
        val ruta = entrada?.destination?.route ?: Destino.INICIO.ruta
        val actual = Destino.entries.firstOrNull { it.ruta == ruta } ?: Destino.INICIO

        fun irA(d: Destino) {
            if (d == actual) return
            nav.navigate(d.ruta) {
                popUpTo(Destino.INICIO.ruta)
                launchSingleTop = true
            }
        }

        ModalNavigationDrawer(
            drawerState = cajon,
            drawerContent = {
                ModalDrawerSheet {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Row(
                            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("AdPass", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Versión ${Actualizador.nombreVersionActual(c)} · en desarrollo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 12.dp, horizontal = 28.dp))
                        Destino.entries.forEach { d ->
                            NavigationDrawerItem(
                                label = { Text(d.titulo) },
                                icon = { Icon(d.icono, contentDescription = null) },
                                selected = d == actual,
                                onClick = {
                                    scope.launch { cajon.close() }
                                    irA(d)
                                },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 12.dp, horizontal = 28.dp))
                        NavigationDrawerItem(
                            label = { Text("Buscar actualizaciones") },
                            icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
                            selected = false,
                            onClick = {
                                scope.launch { cajon.close() }
                                actualizador.comprobar(manual = true)
                            },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                        )
                    }
                }
            },
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(actual.titulo) },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { cajon.open() } }) {
                                Icon(Icons.Filled.Menu, contentDescription = "Abrir menú")
                            }
                        },
                    )
                },
            ) { relleno ->
                NavHost(
                    navController = nav,
                    startDestination = Destino.INICIO.ruta,
                    modifier = Modifier.padding(relleno),
                ) {
                    composable(Destino.INICIO.ruta) { PantallaInicio(irA = { irA(it) }) }
                    composable(Destino.APPS.ruta) { PantallaApps() }
                    composable(Destino.REGISTRO.ruta) { PantallaRegistro() }
                    composable(Destino.GUIA.ruta) { PantallaGuia() }
                    composable(Destino.AJUSTES.ruta) {
                        PantallaAjustes(
                            tema = tema,
                            alCambiarTema = {
                                tema = it
                                Ajustes.ponerTema(c, it)
                            },
                            buscarActualizaciones = { actualizador.comprobar(manual = true) },
                        )
                    }
                }
            }
        }
        DialogosActualizacion(actualizador)
    }
}
