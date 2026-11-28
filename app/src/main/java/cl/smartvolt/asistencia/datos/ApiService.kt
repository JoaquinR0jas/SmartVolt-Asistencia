package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// Contrato Retrofit del microservicio SmartVolt. Las rutas y los JSON siguen
// docs/api-rest.md.
interface ApiService {

    @GET("api/health")
    suspend fun salud(): EstadoSalud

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

    @POST("api/demo/seed")
    suspend fun sembrarDemo(): RespuestaSeed
}

// Respuesta de GET /api/health
data class EstadoSalud(
    val status: String
)

// Cuerpo de PATCH /api/solicitudes/{approvalId}
data class DecisionSolicitud(
    val status: String,
    val approverId: String,
    val decisionNote: String?
)

// Respuesta de POST /api/demo/seed
data class RespuestaSeed(
    val asistencias: Int,
    val solicitudes: Int
)
