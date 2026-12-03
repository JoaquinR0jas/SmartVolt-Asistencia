package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// Contrato Retrofit del microservicio SmartVolt. Las rutas y los JSON siguen
// docs/api-rest.md y el contrato de usuarios del backend.
interface ApiService {

    @GET("api/health")
    suspend fun salud(): EstadoSalud

    @POST("api/auth/login")
    suspend fun login(@Body credenciales: LoginRequest): LoginResponse

    @POST("api/auth/registro")
    suspend fun registrar(@Body datos: RegistroRequest): LoginResponse

    @POST("api/auth/recuperar")
    suspend fun recuperar(@Body datos: RecuperarRequest): RecuperarResponse

    @PUT("api/auth/perfil")
    suspend fun actualizarPerfil(@Body datos: PerfilRequest): Usuario

    @POST("api/auth/logout")
    suspend fun logout()

    @GET("api/auth/me")
    suspend fun me(): Usuario

    @GET("api/faenas/{siteId}")
    suspend fun obtenerFaena(@Path("siteId") siteId: String): Faena

    @PUT("api/faenas/{siteId}")
    suspend fun guardarFaena(@Path("siteId") siteId: String, @Body faena: Faena): Faena

    @GET("api/asistencias")
    suspend fun listarAsistencias(
        @Query("siteId") siteId: String?,
        @Query("workerId") workerId: String?
    ): List<Asistencia>

    @POST("api/asistencias")
    suspend fun crearAsistencia(@Body asistencia: Asistencia): Asistencia

    @GET("api/solicitudes")
    suspend fun listarSolicitudes(
        @Query("siteId") siteId: String?,
        @Query("workerId") workerId: String?
    ): List<SolicitudHoraExtra>

    @POST("api/solicitudes")
    suspend fun crearSolicitud(@Body solicitud: SolicitudHoraExtra): SolicitudHoraExtra

    @PATCH("api/solicitudes/{approvalId}")
    suspend fun actualizarSolicitud(
        @Path("approvalId") approvalId: String,
        @Body decision: DecisionSolicitud
    ): SolicitudHoraExtra

    @GET("api/usuarios")
    suspend fun listarUsuarios(
        @Query("rol") rol: String?,
        @Query("capatazId") capatazId: String?
    ): List<Usuario>

    @GET("api/usuarios/cuadrilla/{capatazId}")
    suspend fun listarCuadrilla(@Path("capatazId") capatazId: String): List<Usuario>

    @POST("api/usuarios")
    suspend fun crearUsuario(@Body usuario: NuevoUsuario): Usuario

    @PUT("api/usuarios/{id}")
    suspend fun actualizarUsuario(
        @Path("id") id: String,
        @Body cambios: ActualizarUsuario
    ): Usuario

    @DELETE("api/usuarios/{id}")
    suspend fun desactivarUsuario(@Path("id") id: String)
}

// Respuesta de GET /api/health
data class EstadoSalud(
    val status: String
)

// Cuerpo de POST /api/auth/login
data class LoginRequest(
    val correo: String,
    val clave: String
)

// Cuerpo de POST /api/auth/registro. El backend asigna el rol OBRERO.
data class RegistroRequest(
    val nombre: String,
    val correo: String,
    val clave: String
)

// Cuerpo de POST /api/auth/recuperar
data class RecuperarRequest(
    val correo: String
)

// Respuesta de POST /api/auth/recuperar. La clave temporal se muestra en la app
// para que el usuario pueda volver a entrar en la demostración.
data class RecuperarResponse(
    val mensaje: String = "",
    val claveTemporal: String? = null
)

// Cuerpo de PUT /api/auth/perfil. La clave solo se envía si se quiere cambiar.
data class PerfilRequest(
    val nombre: String,
    val correo: String,
    val clave: String? = null
)

// Cuerpo de PATCH /api/solicitudes/{approvalId}
data class DecisionSolicitud(
    val status: String,
    val approverId: String,
    val decisionNote: String?
)

// Cuerpo de POST /api/usuarios. El backend asigna el id y la faena.
data class NuevoUsuario(
    val nombre: String,
    val correo: String,
    val clave: String,
    val rol: String,
    val capatazId: String?
)

// Cuerpo de PUT /api/usuarios/{id}. La clave es opcional.
data class ActualizarUsuario(
    val nombre: String,
    val correo: String,
    val rol: String,
    val capatazId: String?,
    val activo: Boolean,
    val clave: String? = null
)
