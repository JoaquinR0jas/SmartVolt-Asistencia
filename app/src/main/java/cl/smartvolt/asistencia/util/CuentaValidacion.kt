package cl.smartvolt.asistencia.util

// Reglas de validación compartidas por registro, recuperación y perfil.
object CuentaValidacion {

    private val formatoCorreo = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun errorNombre(nombre: String): String {
        val valor = nombre.trim()
        return when {
            valor.isEmpty() -> "Ingresa tu nombre."
            valor.length < 3 -> "El nombre debe tener al menos 3 caracteres."
            valor.length > 80 -> "El nombre no puede superar los 80 caracteres."
            else -> ""
        }
    }

    fun errorCorreo(correo: String): String {
        val valor = correo.trim()
        return when {
            valor.isEmpty() -> "Ingresa tu correo electrónico."
            !formatoCorreo.matches(valor) -> "El correo no tiene un formato válido."
            else -> ""
        }
    }

    fun errorClave(clave: String): String = when {
        clave.isBlank() -> "Ingresa una contraseña."
        clave.length < 6 -> "La contraseña debe tener al menos 6 caracteres."
        else -> ""
    }

    fun errorRepeticion(clave: String, repetir: String): String = when {
        repetir.isBlank() -> "Repite la contraseña."
        repetir != clave -> "Las contraseñas no coinciden."
        else -> ""
    }
}
