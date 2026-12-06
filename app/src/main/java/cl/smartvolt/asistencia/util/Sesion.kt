package cl.smartvolt.asistencia.util

import cl.smartvolt.asistencia.modelo.Usuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Guarda la sesión activa mientras la app está abierta.
// El token viaja en cada petición como Authorization: Bearer.
// Los campos son @Volatile porque OkHttp los lee desde otro hilo.
object Sesion {
    @Volatile
    var usuario: Usuario? = null
        private set

    @Volatile
    var token: String? = null
        private set

    // La pantalla observa este flujo para enterarse de que el perfil cambió.
    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual.asStateFlow()

    // Se pone en true cuando el backend responde 401 y hay que volver al login.
    private val _expirada = MutableStateFlow(false)
    val expirada: StateFlow<Boolean> = _expirada.asStateFlow()

    fun iniciar(usuario: Usuario, token: String) {
        this.usuario = usuario
        this.token = token
        _usuarioActual.value = usuario
        _expirada.value = false
    }

    // Refresca el usuario guardado después de editar el perfil.
    fun actualizarUsuario(usuario: Usuario) {
        this.usuario = usuario
        _usuarioActual.value = usuario
    }

    fun cerrar() {
        usuario = null
        token = null
        _usuarioActual.value = null
    }

    // Cierra la sesión y avisa que fue por vencimiento del token.
    fun expirar() {
        cerrar()
        _expirada.value = true
    }
}
