package cl.smartvolt.asistencia

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.SesionLocal
import cl.smartvolt.asistencia.ui.view.LoginView
import cl.smartvolt.asistencia.ui.view.MainContainerView
import cl.smartvolt.asistencia.ui.view.RecuperarView
import cl.smartvolt.asistencia.ui.view.RegistroView
import cl.smartvolt.asistencia.ui.view.SplashView
import cl.smartvolt.asistencia.util.Sesion

// Nombres de las pantallas principales
private const val RUTA_SPLASH = "splash"
private const val RUTA_LOGIN = "login"
private const val RUTA_REGISTRO = "registro"
private const val RUTA_RECUPERAR = "recuperar"
private const val RUTA_PRINCIPAL = "principal"

@Composable
// Controla el paso de splash a login o directo a la app si hay sesión guardada.
fun AppNavHost() {
    val nav = rememberNavController()

    // El usuario es observable: si se edita el perfil, el encabezado se actualiza
    // sin tener que cerrar sesión.
    val usuarioActual by Sesion.usuarioActual.collectAsState()

    // Cuando el usuario cierra sesión, el usuario queda en null y este efecto
    // nos devuelve al login.
    LaunchedEffect(usuarioActual) {
        val ruta = nav.currentDestination?.route
        if (usuarioActual == null && ruta == RUTA_PRINCIPAL) {
            nav.navigate(RUTA_LOGIN) {
                popUpTo(RUTA_PRINCIPAL) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // son tres pantallas nomás: splash, login y el contenedor con las pestañas
    NavHost(navController = nav, startDestination = RUTA_SPLASH) {
        // SPLASH
        composable(RUTA_SPLASH) {
            SplashView(
                validarSesion = { SesionLocal.refrescar(Contenedor.repositorio) },
                onContinuar = {
                    // La sesión se restauró desde SharedPreferences y se
                    // revalidó contra Room antes de entrar.
                    val destino = if (Sesion.actual() != null) RUTA_PRINCIPAL else RUTA_LOGIN
                    nav.navigate(destino) {
                        popUpTo(RUTA_SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        // LOGIN
        composable(RUTA_LOGIN) {
            LoginView(
                onSesionIniciada = {
                    nav.navigate(RUTA_PRINCIPAL) {
                        popUpTo(RUTA_LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onCrearCuenta = {
                    nav.navigate(RUTA_REGISTRO) { launchSingleTop = true }
                },
                onRecuperar = {
                    nav.navigate(RUTA_RECUPERAR) { launchSingleTop = true }
                }
            )
        }

        // REGISTRO PÚBLICO (crea un OBRERO local)
        composable(RUTA_REGISTRO) {
            RegistroView(
                onVolver = { nav.popBackStack() },
                onRegistrado = {
                    nav.navigate(RUTA_PRINCIPAL) {
                        popUpTo(RUTA_LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        // RECUPERACIÓN DE CONTRASEÑA (el administrador restablece la clave)
        composable(RUTA_RECUPERAR) {
            RecuperarView(onVolver = { nav.popBackStack() })
        }

        // CONTENEDOR CON PESTAÑAS
        composable(RUTA_PRINCIPAL) {
            // Si no hay sesión, el efecto de arriba nos devuelve al login.
            val usuario = usuarioActual
            if (usuario != null) {
                MainContainerView(
                    usuario = usuario,
                    onCerrarSesion = {
                        // Solo se borra la sesión: los datos locales se conservan
                        // para el próximo inicio de sesión en este teléfono.
                        Sesion.cerrar()
                    }
                )
            }
        }
    }
}
