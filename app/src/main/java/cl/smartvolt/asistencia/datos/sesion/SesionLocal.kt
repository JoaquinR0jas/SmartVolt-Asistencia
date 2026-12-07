package cl.smartvolt.asistencia.datos.sesion

import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.datos.sesion.Sesion
import kotlinx.coroutines.CancellationException

// Revalida la sesión guardada contra Room antes de dejarla entrar a la app.
// Sirve cuando la base se recreó por una migración, cuando el usuario fue
// desactivado o cuando cambió su nombre, rol o faena.
object SesionLocal {

    suspend fun refrescar(repositorio: Repositorio): Usuario? {
        val actual = Sesion.actual() ?: return null
        return try {
            val vigente = repositorio.obtenerUsuario(actual.id)
            if (vigente == null || !vigente.activo) {
                Sesion.cerrar()
                null
            } else {
                Sesion.actualizarUsuario(vigente)
                vigente
            }
        } catch (cancelado: CancellationException) {
            throw cancelado
        } catch (_: Exception) {
            // Un fallo al leer Room no debe cerrar la sesión del usuario: la
            // app puede seguir mostrando datos locales y reintentar después.
            actual
        }
    }
}
