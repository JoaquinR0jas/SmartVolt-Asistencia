package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import retrofit2.HttpException

// Implementación del repositorio sobre la API REST. Si la faena no existe el
// backend responde 404 y aquí se traduce a null para que la pantalla muestre
// "faena no configurada" en vez de inventar datos.
class RepositorioRemoto(
    private val api: ApiService
) : Repositorio {

    override suspend fun obtenerFaena(siteId: String): Faena? = try {
        api.obtenerFaena(siteId)
    } catch (error: HttpException) {
        if (error.code() == 404) null else throw error
    }

    override suspend fun guardarFaena(faena: Faena): Faena =
        api.guardarFaena(faena.siteId, faena)

    override suspend fun listarAsistencias(
        siteId: String?,
        workerId: String?
    ): List<Asistencia> = api.listarAsistencias(siteId, workerId)

    override suspend fun guardarAsistencia(asistencia: Asistencia): Asistencia =
        api.crearAsistencia(asistencia)

    override suspend fun listarSolicitudes(
        siteId: String?,
        workerId: String?
    ): List<SolicitudHoraExtra> = api.listarSolicitudes(siteId, workerId)

    override suspend fun crearSolicitud(solicitud: SolicitudHoraExtra): SolicitudHoraExtra =
        api.crearSolicitud(solicitud)

    override suspend fun decidirSolicitud(
        approvalId: String,
        estado: String,
        approverId: String,
        nota: String?
    ): SolicitudHoraExtra = api.actualizarSolicitud(
        approvalId,
        DecisionSolicitud(
            status = estado,
            approverId = approverId,
            decisionNote = nota
        )
    )

    // Los filtros son opcionales: null significa "todos" y se manda tal cual
    // como query param para que el backend decida.
    override suspend fun listarUsuarios(rol: Rol?, capatazId: String?): List<Usuario> =
        api.listarUsuarios(rol?.name, capatazId)

    // La cuadrilla siempre se pide por el id del capataz de la sesión.
    override suspend fun listarCuadrilla(capatazId: String): List<Usuario> =
        api.listarCuadrilla(capatazId)

    override suspend fun crearUsuario(usuario: NuevoUsuario): Usuario =
        api.crearUsuario(usuario)

    override suspend fun actualizarUsuario(id: String, cambios: ActualizarUsuario): Usuario =
        api.actualizarUsuario(id, cambios)

    override suspend fun desactivarUsuario(id: String) =
        api.desactivarUsuario(id)
}
