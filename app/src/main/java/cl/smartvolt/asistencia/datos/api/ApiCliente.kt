package cl.smartvolt.asistencia.datos.api

import cl.smartvolt.asistencia.BuildConfig
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// Crea el cliente Retrofit del backend opcional de sincronización. La URL base
// viene de BuildConfig.API_BASE_URL y ServidorInterceptor la reescribe con la
// URL guardada por el usuario. No se envía Authorization.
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
        }

        val constructor = OkHttpClient.Builder()
            .addInterceptor(registro)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)

        if (reescribirServidor) {
            constructor.addInterceptor(ServidorInterceptor())
        }

        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

        return Retrofit.Builder()
            .baseUrl(url)
            .client(constructor.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
