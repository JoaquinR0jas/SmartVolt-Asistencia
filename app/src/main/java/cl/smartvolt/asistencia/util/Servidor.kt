package cl.smartvolt.asistencia.util

import android.content.Context
import android.content.SharedPreferences
import cl.smartvolt.asistencia.BuildConfig
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

// URL del backend SmartVolt configurable sin recompilar la app. Se guarda en
// SharedPreferences y el interceptor la aplica a cada llamada del backend.
object Servidor {

    private const val PREFERENCIAS = "smartvolt_servidor"
    private const val CLAVE_URL = "base_url"
    const val URL_POR_DEFECTO = "https://smartvolt-api.onrender.com/"

    @Volatile
    private var prefs: SharedPreferences? = null

    // Prepara las preferencias con la URL por defecto la primera vez.
    fun iniciar(context: Context) {
        val almacen = context.applicationContext
            .getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
        prefs = almacen
        if (!almacen.contains(CLAVE_URL)) {
            almacen.edit().putString(CLAVE_URL, BuildConfig.API_BASE_URL).apply()
        }
    }

    // URL activa. Si aún no se inicializó, usa la compilada.
    fun baseUrl(): String = prefs?.getString(CLAVE_URL, null) ?: BuildConfig.API_BASE_URL

    // Guarda una URL normalizada y devuelve lo que quedó almacenado.
    fun guardar(url: String): String {
        val limpia = normalizar(url)
        prefs?.edit()?.putString(CLAVE_URL, limpia)?.apply()
        return limpia
    }

    // Normaliza scheme, host y barra final. Acepta "10.0.2.2:8080".
    fun normalizar(url: String): String {
        val texto = url.trim().ifBlank { URL_POR_DEFECTO }
        val conEsquema = when {
            texto.startsWith("http://", ignoreCase = true) -> texto
            texto.startsWith("https://", ignoreCase = true) -> texto
            else -> "http://$texto"
        }
        return if (conEsquema.endsWith("/")) conEsquema else "$conEsquema/"
    }

    // Convierte la URL configurada en HttpUrl para reescribir las peticiones.
    fun urlBase(url: String = baseUrl()): HttpUrl? = normalizar(url).toHttpUrlOrNull()
}
