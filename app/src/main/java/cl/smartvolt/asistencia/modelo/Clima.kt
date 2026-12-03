package cl.smartvolt.asistencia.modelo

import com.google.gson.annotations.SerializedName

// Clima actual de la faena. Se arma con la respuesta de Open-Meteo y se muestra
// en la tarjeta "Clima en la faena" de la pantalla de inicio.
data class Clima(
    val temperatura: Double,
    val viento: Double,
    val precipitacion: Double,
    val hora: String,
    val unidadTemperatura: String = "°C",
    val unidadViento: String = "km/h",
    val unidadPrecipitacion: String = "mm"
)

// Respuesta cruda de GET https://api.open-meteo.com/v1/forecast
data class ClimaRespuesta(
    @SerializedName("current") val actual: ClimaActual? = null,
    @SerializedName("current_units") val unidades: ClimaUnidades? = null
)

data class ClimaActual(
    @SerializedName("time") val hora: String? = null,
    @SerializedName("temperature_2m") val temperatura: Double? = null,
    @SerializedName("wind_speed_10m") val viento: Double? = null,
    @SerializedName("precipitation") val precipitacion: Double? = null
)

data class ClimaUnidades(
    @SerializedName("temperature_2m") val temperatura: String? = null,
    @SerializedName("wind_speed_10m") val viento: String? = null,
    @SerializedName("precipitation") val precipitacion: String? = null
)

// Convierte la respuesta del servicio externo al modelo de la app. Si falta el
// bloque current se devuelve null y la pantalla muestra el error de clima.
fun ClimaRespuesta.aClima(): Clima? {
    val datos = actual ?: return null
    return Clima(
        temperatura = datos.temperatura ?: return null,
        viento = datos.viento ?: return null,
        precipitacion = datos.precipitacion ?: return null,
        hora = datos.hora.orEmpty(),
        unidadTemperatura = unidades?.temperatura ?: "°C",
        unidadViento = unidades?.viento ?: "km/h",
        unidadPrecipitacion = unidades?.precipitacion ?: "mm"
    )
}
