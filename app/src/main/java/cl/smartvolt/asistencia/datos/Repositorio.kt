package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario

// Contrato de datos de la app. Los ViewModels dependen de esta interfaz y no de
// Retrofit, así las pruebas pueden inyectar un mock con MockK.
interface Repositorio {

    suspend fun obtenerFaena(siteId: String): Faena?

    suspend fun guardarFaena(faena: Faena): Faena

    suspend fun listarAsistencias(siteId: String?, workerId: String?): List<Asistencia>

    suspend fun guardarAsistencia(asistencia: Asistencia): Asistencia

    suspend fun listarSolicitudes(siteId: String?, workerId: String?): List<SolicitudHoraExtra>

    suspend fun crearSolicitud(solicitud: SolicitudHoraExtra): SolicitudHoraExtra

    suspend fun decidirSolicitud(
        approvalId: String,
        estado: String,
        approverId: String,
        nota: String?
    ): SolicitudHoraExtra

    suspend fun listarUsuarios(rol: Rol? = null, capatazId: String? = null): List<Usuario>

    suspend fun listarCuadrilla(capatazId: String): List<Usuario>

    suspend fun crearUsuario(usuario: NuevoUsuario): Usuario

    suspend fun actualizarUsuario(id: String, cambios: ActualizarUsuario): Usuario

    suspend fun desactivarUsuario(id: String)

    // Borra la copia local al cerrar sesión o cambiar de servidor.
    suspend fun limpiarCache() = Unit
}
