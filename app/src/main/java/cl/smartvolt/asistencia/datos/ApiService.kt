package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Contrato del backend opcional de sincronización. No hay login, token ni
// endpoints de usuarios: la app funciona completa sin que este servidor exista.
interface ApiService {

    @GET("api/health")
    suspend fun salud(): EstadoSalud

    @GET("api/faenas/{siteId}")
    suspend fun obtenerFaena(@Path("siteId") siteId: String): Faena

    @POST("api/sync/marcas")
    suspend fun sincronizarMarcas(@Body marcas: List<Asistencia>): Recibidas

    @POST("api/sync/solicitudes")
    suspend fun sincronizarSolicitudes(@Body solicitudes: List<SolicitudHoraExtra>): Recibidas

    @PUT("api/sync/faena")
    suspend fun subirFaena(@Body faena: Faena): Faena
}

// Respuesta de GET /api/health
data class EstadoSalud(
    val status: String
)

// Respuesta de los lotes de sincronización.
data class Recibidas(
    val recibidas: Int = 0
)
