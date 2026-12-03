package cl.smartvolt.asistencia.util

import cl.smartvolt.asistencia.modelo.Usuario

// Guarda la sesión activa mientras la app está abierta.
// El token viaja en cada petición como Authorization: Bearer.
object Sesion {
    var usuario: Usuario? = null
    var token: String? = null

    fun iniciar(usuario: Usuario, token: String) {
        this.usuario = usuario
        this.token = token
    }

    fun cerrar() {
        usuario = null
        token = null
    }
}
