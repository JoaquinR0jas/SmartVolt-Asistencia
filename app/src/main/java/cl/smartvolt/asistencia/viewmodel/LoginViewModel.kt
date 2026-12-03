package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.mensajeDeLogin
import cl.smartvolt.asistencia.util.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Datos del formulario de login
data class LoginUiState(
    val correo: String = "",
    val contrasena: String = "",
    val errorCorreo: String = "",
    val errorContrasena: String = "",
    val mensaje: String = "",
    val mensajeEsError: Boolean = false,
    val cargando: Boolean = false,
    val sesionIniciada: Boolean = false
)

// Autentica contra el backend. Ya no valida contra listas locales de demo.
class LoginViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.auth)

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    // Formato de correo equivalente al que usa Android, sin depender de Patterns
    // para que las pruebas unitarias corran en la JVM.
    private val formatoCorreo = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    // Guarda el correo y limpia el error anterior
    fun actualizarCorreo(valor: String) {
        _uiState.update { it.copy(correo = valor, errorCorreo = "", mensaje = "") }
    }

    // Guarda la contraseña y limpia el error anterior
    fun actualizarContrasena(valor: String) {
        _uiState.update { it.copy(contrasena = valor, errorContrasena = "", mensaje = "") }
    }

    // Valida el formulario y pide el token al backend.
    fun ingresar() {
        val estado = _uiState.value
        if (estado.cargando) return

        val errorCorreo = when {
            estado.correo.isBlank() -> "Ingresa tu correo electrónico."
            !formatoCorreo.matches(estado.correo.trim()) ->
                "El correo no tiene un formato válido."
            else -> ""
        }
        val errorContrasena = when {
            estado.contrasena.isBlank() -> "Ingresa tu contraseña."
            estado.contrasena.length < 6 -> "La contraseña debe tener al menos 6 caracteres."
            else -> ""
        }

        if (errorCorreo.isNotEmpty() || errorContrasena.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    errorCorreo = errorCorreo,
                    errorContrasena = errorContrasena,
                    mensaje = "",
                    mensajeEsError = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(cargando = true, mensaje = "", mensajeEsError = false)
            }
            try {
                val respuesta = authRepository.login(estado.correo.trim(), estado.contrasena)
                // Limpia la caché anterior para no mezclar datos de otra sesión.
                runCatching { Contenedor.repositorio.limpiarCache() }
                Sesion.iniciar(respuesta.usuario, respuesta.token)
                _uiState.update {
                    it.copy(
                        cargando = false,
                        sesionIniciada = true,
                        mensaje = "Bienvenido, ${respuesta.usuario.nombre}.",
                        mensajeEsError = false
                    )
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        mensaje = mensajeDeLogin(error),
                        mensajeEsError = true
                    )
                }
            }
        }
    }
}
