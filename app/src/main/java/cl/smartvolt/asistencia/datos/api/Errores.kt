package cl.smartvolt.asistencia.datos.api

import com.google.gson.JsonParser
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.HttpException

// Traduce los errores de red a un texto que se pueda mostrar en pantalla.
fun mensajeDeRed(error: Throwable): String = when (error) {
    is UnknownHostException,
    is ConnectException,
    is SocketTimeoutException,
    is IOException -> "No se pudo conectar con el servidor. Revisa tu red e intenta de nuevo."

    // Códigos que puede devolver el backend opcional de sincronización.
    is HttpException -> when (error.code()) {
        400 -> mensajeDelBackend(error)
            ?: "Los datos enviados no son válidos. Revisa el formulario."
        404 -> "El servidor no encontró la información solicitada."
        409 -> mensajeDelBackend(error) ?: "El registro ya existe en el servidor."
        else -> "El servidor respondió con un error (${error.code()}). Intenta de nuevo."
    }

    else -> "Ocurrió un error al cargar los datos. Intenta de nuevo."
}

// En 400 y 409 el backend suele mandar {"error":"texto"}. Si viene, mostramos
// ese texto; si no se puede leer el cuerpo, devolvemos null y usamos el genérico.
private fun mensajeDelBackend(error: HttpException): String? = runCatching {
    val cuerpo = error.response()?.errorBody()?.string().orEmpty()
    if (cuerpo.isBlank()) return@runCatching null
    JsonParser.parseString(cuerpo).asJsonObject.get("error")?.asString?.trim()
}.getOrNull()?.takeIf { it.isNotEmpty() }
