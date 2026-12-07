package cl.smartvolt.asistencia.datos.api

import cl.smartvolt.asistencia.modelo.Clima
import cl.smartvolt.asistencia.modelo.ClimaRespuesta
import cl.smartvolt.asistencia.modelo.aClima
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

// Contrato de la API pública Open-Meteo. No usa token ni el cliente del backend
// SmartVolt, por lo que la URL configurable del servidor no la afecta.
interface ClimaApiService {
    @GET("v1/forecast")
    suspend fun actual(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = CAMPOS_ACTUALES,
        @Query("timezone") timezone: String = "auto"
    ): ClimaRespuesta

    companion object {
        const val CAMPOS_ACTUALES = "temperature_2m,wind_speed_10m,precipitation"
    }
}

// Cliente Retrofit propio para Open-Meteo.
object ClimaApiCliente {
    const val URL_BASE = "https://api.open-meteo.com/"

    fun crear(baseUrl: String = URL_BASE): ClimaApiService = Retrofit.Builder()
        .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ClimaApiService::class.java)
}

// Repositorio del clima de la faena.
interface ClimaRepositorio {
    suspend fun obtener(latitude: Double, longitude: Double): Clima
}

// Implementación sobre Open-Meteo. Si la respuesta no trae el bloque actual se
// informa un error para que la tarjeta muestre "No se pudo cargar el clima".
class ClimaRepositorioRemoto(
    private val api: ClimaApiService
) : ClimaRepositorio {

    override suspend fun obtener(latitude: Double, longitude: Double): Clima =
        api.actual(latitude, longitude).aClima()
            ?: throw IllegalStateException("El servicio de clima no devolvió datos.")
}
