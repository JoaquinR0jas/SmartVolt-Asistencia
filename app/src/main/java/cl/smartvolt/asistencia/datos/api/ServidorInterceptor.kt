package cl.smartvolt.asistencia.datos.api

import cl.smartvolt.asistencia.util.Servidor
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

// Reescribe scheme, host y puerto de las llamadas al backend SmartVolt para que
// apunten a la URL guardada. El path y los query params se conservan. Las
// llamadas a Open-Meteo usan otro cliente y no pasan por este interceptor.
class ServidorInterceptor(
    private val proveedor: () -> String = { Servidor.baseUrl() }
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val destino = Servidor.urlBase(proveedor())
            ?: return chain.proceed(original)
        val nueva = reescribir(original.url, destino)
        return chain.proceed(original.newBuilder().url(nueva).build())
    }

    companion object {
        // Conserva path y query; solo cambia el origen de la petición.
        fun reescribir(url: HttpUrl, destino: HttpUrl): HttpUrl = url.newBuilder()
            .scheme(destino.scheme)
            .host(destino.host)
            .port(destino.port)
            .build()
    }
}
