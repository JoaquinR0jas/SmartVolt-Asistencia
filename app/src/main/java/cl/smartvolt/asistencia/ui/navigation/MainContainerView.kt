package cl.smartvolt.asistencia.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.ui.components.SmartVoltTopBar
import cl.smartvolt.asistencia.datos.sesion.Sesion
import cl.smartvolt.asistencia.ui.view.admin.FaenaView
import cl.smartvolt.asistencia.ui.view.admin.UsuariosView
import cl.smartvolt.asistencia.ui.view.capataz.CuadrillaView
import cl.smartvolt.asistencia.ui.view.capataz.PanelView
import cl.smartvolt.asistencia.ui.view.compartido.HorasExtraView
import cl.smartvolt.asistencia.ui.view.compartido.ReporteView
import cl.smartvolt.asistencia.ui.view.comun.GestionView
import cl.smartvolt.asistencia.ui.view.comun.InicioView
import cl.smartvolt.asistencia.ui.view.comun.PerfilView
import cl.smartvolt.asistencia.ui.view.obrero.AsistenciaView
import cl.smartvolt.asistencia.ui.view.obrero.HistorialView

// Rutas internas de las pestañas y pantallas
private const val RUTA_INICIO = "inicio"
private const val RUTA_ASISTENCIA = "asistencia"
private const val RUTA_HISTORIAL = "historial"
private const val RUTA_GESTION = "gestion"
private const val RUTA_PANEL = "panel"
private const val RUTA_FAENA = "faena"
private const val RUTA_REPORTE = "reporte"
private const val RUTA_HORAS_EXTRA = "horas_extra"
private const val RUTA_USUARIOS = "usuarios"
private const val RUTA_CUADRILLA = "cuadrilla"
private const val RUTA_PERFIL = "perfil"

// Una pestaña de la barra inferior
private data class Pestana(val ruta: String, val etiqueta: String, val icono: ImageVector)

// Pestañas visibles en la barra inferior
private val pestanas = listOf(
    Pestana(RUTA_INICIO, "Inicio", Icons.Outlined.Home),
    Pestana(RUTA_ASISTENCIA, "Asistencia", Icons.Outlined.MyLocation),
    Pestana(RUTA_HISTORIAL, "Historial", Icons.Outlined.History),
    Pestana(RUTA_GESTION, "Gestión", Icons.Outlined.Settings)
)

@Composable
// Contenedor con barra inferior y navegación interna
fun MainContainerView(
    usuario: Usuario,
    onCerrarSesion: () -> Unit
) {
    // Controlador de navegación de las pestañas
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rutaActual = entrada?.destination?.route ?: RUTA_INICIO
    val mostrarBarra = pestanas.any { it.ruta == rutaActual }
    // Los guardias de rol usan la sesión viva, no una copia de cuando se abrió
    // el contenedor. Así un cambio de rol o una baja se refleja al instante.
    val usuarioSesion = usuarioVigente(usuario)

    // la barra de abajo solo aparece en las pestañas, no en las pantallas internas
    Scaffold(
        bottomBar = {
            if (mostrarBarra) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    pestanas.forEach { pestana ->
                        NavigationBarItem(
                            selected = rutaActual == pestana.ruta,
                            onClick = { nav.irAPestana(pestana.ruta) },
                            icon = {
                                Icon(pestana.icono, contentDescription = pestana.etiqueta)
                            },
                            label = { Text(pestana.etiqueta) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        // PANTALLAS INTERNAS
        NavHost(
            navController = nav,
            startDestination = RUTA_INICIO,
            modifier = Modifier.padding(padding)
        ) {
            composable(RUTA_INICIO) {
                // El saludo cambia si se edita el perfil, sin depender de que
                // el contenedor se vuelva a crear.
                InicioView(
                    usuario = usuarioSesion,
                    onIrAsistencia = { nav.irAPestana(RUTA_ASISTENCIA) },
                    onIrHistorial = { nav.irAPestana(RUTA_HISTORIAL) },
                    onAbrirPanel = { nav.navigate(RUTA_PANEL) { launchSingleTop = true } },
                    onAbrirFaena = { nav.navigate(RUTA_FAENA) { launchSingleTop = true } },
                    onAbrirReporte = { nav.navigate(RUTA_REPORTE) { launchSingleTop = true } },
                    onAbrirHorasExtra = {
                        nav.navigate(RUTA_HORAS_EXTRA) { launchSingleTop = true }
                    }
                )
            }

            composable(RUTA_ASISTENCIA) {
                AsistenciaView()
            }

            composable(RUTA_HISTORIAL) {
                HistorialView()
            }

            composable(RUTA_GESTION) {
                // El nombre y el correo salen de la sesión viva, no del valor
                // que se pasó al abrir el contenedor.
                GestionView(
                    usuario = usuarioSesion,
                    onAbrirPanel = { nav.navigate(RUTA_PANEL) { launchSingleTop = true } },
                    onAbrirFaena = { nav.navigate(RUTA_FAENA) { launchSingleTop = true } },
                    onAbrirReporte = { nav.navigate(RUTA_REPORTE) { launchSingleTop = true } },
                    onAbrirHorasExtra = {
                        nav.navigate(RUTA_HORAS_EXTRA) { launchSingleTop = true }
                    },
                    onAbrirUsuarios = { nav.navigate(RUTA_USUARIOS) { launchSingleTop = true } },
                    onAbrirCuadrilla = { nav.navigate(RUTA_CUADRILLA) { launchSingleTop = true } },
                    onAbrirPerfil = { nav.navigate(RUTA_PERFIL) { launchSingleTop = true } },
                    onCerrarSesion = onCerrarSesion
                )
            }

            // panel operativo: solo administrador y capataz
            composable(RUTA_PANEL) {
                if (usuarioSesion.rol == Rol.ADMIN || usuarioSesion.rol == Rol.CAPATAZ) {
                    PanelView(onVolver = { nav.popBackStack() })
                } else {
                    AccesoDenegado(
                        titulo = "Panel de faena",
                        detalle = "Esta sección está disponible para administradores y capataces.",
                        onVolver = { nav.popBackStack() }
                    )
                }
            }

            // usuarios: solo el administrador crea y desactiva cuentas
            composable(RUTA_USUARIOS) {
                if (usuarioSesion.rol != Rol.ADMIN) {
                    AccesoDenegado(
                        titulo = "Usuarios",
                        detalle = "Solo el administrador puede ver y administrar los usuarios.",
                        onVolver = { nav.popBackStack() }
                    )
                } else {
                    UsuariosView(onVolver = { nav.popBackStack() })
                }
            }

            // perfil propio para todos los roles
            composable(RUTA_PERFIL) {
                PerfilView(
                    usuario = usuarioSesion,
                    onVolver = { nav.popBackStack() }
                )
            }

            // solo el capataz ve su propia cuadrilla
            composable(RUTA_CUADRILLA) {
                if (usuarioSesion.rol != Rol.CAPATAZ) {
                    AccesoDenegado(
                        titulo = "Mi cuadrilla",
                        detalle = "Esta sección está disponible para el capataz.",
                        onVolver = { nav.popBackStack() }
                    )
                } else {
                    CuadrillaView(
                        usuario = usuarioSesion,
                        onVolver = { nav.popBackStack() }
                    )
                }
            }

            // el admin es el único que puede cambiar la faena
            composable(RUTA_FAENA) {
                if (usuarioSesion.rol != Rol.ADMIN) {
                    AccesoDenegado(
                        titulo = "Faena",
                        detalle = "Solo el administrador puede cambiar el lugar de la faena.",
                        onVolver = { nav.popBackStack() }
                    )
                } else {
                    FaenaView(
                        onVolver = { nav.popBackStack() },
                        onGuardado = { nav.popBackStack() }
                    )
                }
            }

            composable(RUTA_REPORTE) {
                if (usuarioSesion.rol != Rol.ADMIN && usuarioSesion.rol != Rol.CAPATAZ) {
                    AccesoDenegado(
                        titulo = "Registro del mes",
                        detalle = "Solo el administrador y el capataz pueden ver el registro.",
                        onVolver = { nav.popBackStack() }
                    )
                } else {
                    ReporteView(
                        siteName = "",
                        rol = usuarioSesion.rol,
                        onVolver = { nav.popBackStack() }
                    )
                }
            }

            composable(RUTA_HORAS_EXTRA) {
                when (usuarioSesion.rol) {
                    Rol.OBRERO, Rol.ADMIN -> HorasExtraView(
                        usuario = usuarioSesion,
                        onVolver = { nav.popBackStack() }
                    )

                    else -> AccesoDenegado(
                        titulo = "Horas extra",
                        detalle = "Esta sección está disponible para obreros y administradores.",
                        onVolver = { nav.popBackStack() }
                    )
                }
            }
        }
    }
}

// Cambia de pestaña guardando el estado
private fun NavHostController.irAPestana(ruta: String) {
    navigate(ruta) {
        popUpTo(RUTA_INICIO) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

// Devuelve el usuario actual de la sesión. Si el flujo todavía no tiene valor,
// usa el usuario con el que se abrió el contenedor.
@Composable
private fun usuarioVigente(inicial: Usuario): Usuario {
    val actual by Sesion.usuarioActual.collectAsState()
    return actual ?: inicial
}

@Composable
// Pantalla que se muestra si el rol no tiene permiso
private fun AccesoDenegado(
    titulo: String,
    detalle: String,
    onVolver: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            SmartVoltTopBar(
                title = titulo,
                subtitle = "Acceso restringido",
                onBack = onVolver
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = detalle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Vuelve atrás para continuar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
