package cl.smartvolt.asistencia.viewmodel.comun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.datos.repositorio.ResultadoAutenticacion
import cl.smartvolt.asistencia.datos.sesion.Sesion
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

// Autentica contra la tabla local de usuarios. No llama al backend.
class LoginViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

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

    // Rellena el formulario con una de las cuentas de demostración.
    fun usarCuenta(correo: String, clave: String) {
        _uiState.update {
            it.copy(
                correo = correo,
                contrasena = clave,
                errorCorreo = "",
                errorContrasena = "",
                mensaje = ""
            )
        }
    }

    // Valida el formulario y autentica contra Room.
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
                when (
                    val resultado = repositorio.autenticar(
                        estado.correo.trim(),
                        estado.contrasena
                    )
                ) {
                    is ResultadoAutenticacion.Exito -> {
                        Sesion.iniciar(resultado.usuario)
                        _uiState.update {
                            it.copy(
                                cargando = false,
                                sesionIniciada = true,
                                mensaje = "Bienvenido, ${resultado.usuario.nombre}.",
                                mensajeEsError = false
                            )
                        }
                    }

                    ResultadoAutenticacion.CredencialesInvalidas -> _uiState.update {
                        it.copy(
                            cargando = false,
                            mensaje = "Correo o contraseña incorrectos.",
                            mensajeEsError = true
                        )
                    }

                    ResultadoAutenticacion.CuentaDesactivada -> _uiState.update {
                        it.copy(
                            cargando = false,
                            mensaje = "La cuenta está desactivada.",
                            mensajeEsError = true
                        )
                    }
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        mensaje = "No se pudo iniciar sesión. Intenta de nuevo.",
                        mensajeEsError = true
                    )
                }
            }
        }
    }
}
