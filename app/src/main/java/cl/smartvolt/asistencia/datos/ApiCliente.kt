package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.BuildConfig
import cl.smartvolt.asistencia.util.Sesion
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// Crea el cliente Retrofit una sola vez por proceso. La URL base viene de
// BuildConfig.API_BASE_URL, que se configura con la propiedad smartvoltApiUrl.
object ApiCliente {

    fun crear(baseUrl: String = BuildConfig.API_BASE_URL): ApiService {
        val registro = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
        }

        // Agrega el token de la sesión a cada petición autenticada.
        val autorizacion = Interceptor { cadena ->
            val token = Sesion.token
            val peticion = if (token.isNullOrBlank()) {
                cadena.request()
            } else {
                cadena.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
            cadena.proceed(peticion)
        }

        val cliente = OkHttpClient.Builder()
            .addInterceptor(autorizacion)
            .addInterceptor(registro)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        return Retrofit.Builder()
            .baseUrl(url)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
