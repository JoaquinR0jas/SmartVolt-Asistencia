package cl.smartvolt.asistencia

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.ui.view.LoginView
import cl.smartvolt.asistencia.ui.view.MainContainerView
import cl.smartvolt.asistencia.ui.view.RecuperarView
import cl.smartvolt.asistencia.ui.view.RegistroView
import cl.smartvolt.asistencia.ui.view.SplashView
import cl.smartvolt.asistencia.util.Sesion
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Nombres de las tres pantallas principales
private const val RUTA_SPLASH = "splash"
private const val RUTA_LOGIN = "login"
private const val RUTA_REGISTRO = "registro"
private const val RUTA_RECUPERAR = "recuperar"
private const val RUTA_PRINCIPAL = "principal"

@Composable
// Controla el paso de splash a login y luego a la app
fun AppNavHost() {
    val nav = rememberNavController()
    val alcance = rememberCoroutineScope()

    // El usuario es observable: si se edita el perfil, el encabezado se actualiza
    // sin tener que cerrar sesión.
    val usuarioActual by Sesion.usuarioActual.collectAsState()
    // Cuando el repositorio detecta un 401, o cuando el usuario cierra sesión,
    // el usuario queda en null y este efecto nos devuelve al login.
    val sesionExpirada by Sesion.expirada.collectAsState()

    LaunchedEffect(usuarioActual, sesionExpirada) {
        val ruta = nav.currentDestination?.route
        if ((usuarioActual == null || sesionExpirada) && ruta == RUTA_PRINCIPAL) {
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
                onContinuar = {
                    nav.navigate(RUTA_LOGIN) {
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

        // REGISTRO PÚBLICO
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

        // RECUPERACIÓN DE CONTRASEÑA
        composable(RUTA_RECUPERAR) {
            RecuperarView(onVolver = { nav.popBackStack() })
        }

        // CONTENEDOR CON PESTAÑAS
        composable(RUTA_PRINCIPAL) {
            // Si no hay sesión, el efecto de arriba nos devuelve al login.
            val usuario = usuarioActual
            if (usuario == null) {
                // Sin sesión no dibujamos nada mientras se hace la navegación.
            } else {
                MainContainerView(
                    usuario = usuario,
                    onCerrarSesion = {
                        // avisa al backend y limpia token y usuario aunque la red falle
                        alcance.launch {
                            withTimeoutOrNull(5_000) {
                                runCatching { Contenedor.auth.logout() }
                            }
                            // Borra la copia local para que otro usuario no vea estos datos.
                            runCatching { Contenedor.repositorio.limpiarCache() }
                            // Al dejarlo en null, el efecto de arriba vuelve al login.
                            Sesion.cerrar()
                        }
                    }
                )
            }
        }
    }
}
