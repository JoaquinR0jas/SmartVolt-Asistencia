package cl.smartvolt.asistencia.datos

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

    is HttpException -> when (error.code()) {
        404 -> "El servidor no encontró la información solicitada."
        409 -> "El registro ya existe en el servidor."
        else -> "El servidor respondió con un error (${error.code()}). Intenta de nuevo."
    }

    else -> "Ocurrió un error al cargar los datos. Intenta de nuevo."
}
