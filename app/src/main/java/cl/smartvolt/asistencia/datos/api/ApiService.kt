package cl.smartvolt.asistencia.datos.api

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.IntentoAsistencia
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.UsuarioSaneado
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Contrato del backend opcional de sincronizacion. No hay login ni token:
// la app funciona completa sin que este servidor exista. Los usuarios se
// envian saneados, sin clave ni hash, solo para que se puedan ver en el
// navegador y para resolver el nombre de las marcas.
interface ApiService {

    @GET("api/health")
    suspend fun salud(): EstadoSalud

    @GET("api/faenas/{siteId}")
    suspend fun obtenerFaena(@Path("siteId") siteId: String): Faena

    @POST("api/sync/usuarios")
    suspend fun sincronizarUsuarios(@Body usuarios: List<UsuarioSaneado>): Recibidas

    @POST("api/sync/marcas")
    suspend fun sincronizarMarcas(@Body marcas: List<Asistencia>): Recibidas

    @POST("api/sync/intentos")
    suspend fun sincronizarIntentos(@Body intentos: List<IntentoAsistencia>): Recibidas

    @POST("api/sync/solicitudes")
    suspend fun sincronizarSolicitudes(@Body solicitudes: List<SolicitudHoraExtra>): Recibidas

    @PUT("api/sync/faena")
    suspend fun subirFaena(@Body faena: Faena): Faena
}

// Respuesta de GET /api/health
data class EstadoSalud(
    val status: String
)

// Respuesta de los lotes de sincronizacion.
data class Recibidas(
    val recibidas: Int = 0
)
