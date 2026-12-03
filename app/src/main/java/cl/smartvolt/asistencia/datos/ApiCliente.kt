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
// BuildConfig.API_BASE_URL, pero el interceptor ServidorInterceptor la reescribe
// con la URL guardada por el usuario en la pantalla de login.
object ApiCliente {

    fun crear(
        baseUrl: String = BuildConfig.API_BASE_URL,
        reescribirServidor: Boolean = true
    ): ApiService {
        val registro = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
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

        val constructor = OkHttpClient.Builder()
            .addInterceptor(registro)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)

        if (reescribirServidor) {
            constructor.addInterceptor(ServidorInterceptor())
        }

        val cliente = constructor.addInterceptor(autorizacion).build()
        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        return Retrofit.Builder()
            .baseUrl(url)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
