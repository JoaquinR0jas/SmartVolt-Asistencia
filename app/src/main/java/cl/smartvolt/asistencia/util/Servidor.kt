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
    // La URL compilada es la fuente del valor por defecto.
    val URL_POR_DEFECTO: String = BuildConfig.API_BASE_URL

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

    // El backend es opcional. Si la URL queda vacía, la sincronización se omite
    // y la app sigue trabajando solo con Room.
    fun configurado(): Boolean = baseUrl().isNotBlank()
    // Guarda una URL normalizada y devuelve lo que quedó almacenado.
    // Una URL vacía desactiva la sincronización: la app sigue en modo local.
    fun guardar(url: String): String {
        if (url.isBlank()) {
            prefs?.edit()?.putString(CLAVE_URL, "")?.apply()
            return ""
        }
        val limpia = normalizar(url)
        if (validar(url) != null) return baseUrl()
        prefs?.edit()?.putString(CLAVE_URL, limpia)?.apply()
        return limpia
    }

    // Mensaje de error si la URL no sirve; null si es válida o si viene vacía.
    fun validar(url: String): String? {
        if (url.isBlank()) return null
        val limpio = url.trim()
        // Solo se aceptan los esquemas http y https.
        val tieneEsquema = limpio.contains("://")
        if (tieneEsquema &&
            !limpio.startsWith("http://", ignoreCase = true) &&
            !limpio.startsWith("https://", ignoreCase = true)
        ) {
            return "Usa una dirección http:// o https://."
        }
        val destino = normalizar(limpio).toHttpUrlOrNull()
            ?: return "La URL no es válida. Revisa el formato e intenta de nuevo."
        if (destino.scheme != "http" && destino.scheme != "https") {
            return "Usa una dirección http:// o https://."
        }
        // El manifiesto release bloquea HTTP. Se avisa antes de guardar una URL
        // que igual no podría sincronizar.
        if (!BuildConfig.DEBUG && destino.scheme == "http") {
            return "En esta versión usa una dirección https://."
        }
        if (destino.host.isBlank()) {
            return "La URL no tiene un servidor."
        }
        return null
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
