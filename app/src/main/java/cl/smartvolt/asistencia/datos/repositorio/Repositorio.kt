package cl.smartvolt.asistencia.datos.repositorio

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.IntentoAsistencia
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario

// Resultado del login local. Permite distinguir credenciales malas de una
// cuenta desactivada sin consultar ningún servidor.
sealed interface ResultadoAutenticacion {
    data class Exito(val usuario: Usuario) : ResultadoAutenticacion
    data object CredencialesInvalidas : ResultadoAutenticacion
    data object CuentaDesactivada : ResultadoAutenticacion
}

// Resultado de un intento de sincronización con el backend opcional.
data class ResultadoSincronizacion(
    val enviadas: Int,
    val pendientes: Int,
    val mensaje: String,
    val exito: Boolean,
    val configurado: Boolean = true
)

// Datos para crear un usuario local. La clave se hashea antes de guardarse.
data class NuevoUsuario(
    val nombre: String,
    val correo: String,
    val clave: String,
    val rol: String,
    val capatazId: String?
)

// Cambios de un usuario ya existente. La clave es opcional.
data class ActualizarUsuario(
    val nombre: String,
    val correo: String,
    val rol: String,
    val capatazId: String?,
    val activo: Boolean,
    val clave: String? = null
)

// Contrato de datos de la app. Room es la fuente principal; los ViewModels
// dependen de esta interfaz y no de Retrofit, así las pruebas inyectan un doble.
interface Repositorio {

    suspend fun autenticar(correo: String, clave: String): ResultadoAutenticacion

    suspend fun obtenerUsuario(id: String): Usuario?

    suspend fun actualizarPerfil(id: String, nombre: String, correo: String, clave: String?): Usuario

    suspend fun registrarObrero(
        nombre: String,
        correo: String,
        clave: String,
        capatazId: String?
    ): Usuario

    suspend fun restablecerClave(id: String, nuevaClave: String): Boolean

    suspend fun solicitarRecuperacion(correo: String): String

    suspend fun obtenerFaena(siteId: String): Faena?

    suspend fun guardarFaena(faena: Faena): Faena

    suspend fun listarAsistencias(siteId: String?, workerId: String?): List<Asistencia>

    suspend fun guardarAsistencia(asistencia: Asistencia): Asistencia

    suspend fun listarIntentos(siteId: String?, workerId: String?): List<IntentoAsistencia>

    suspend fun guardarIntento(intento: IntentoAsistencia): IntentoAsistencia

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

    suspend fun sincronizarPendientes(): ResultadoSincronizacion

    suspend fun contarPendientes(): Int
}
