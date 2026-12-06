package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.mensajeDeRed
import cl.smartvolt.asistencia.util.CuentaValidacion
import cl.smartvolt.asistencia.util.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Formulario de creación de cuenta. El registro público siempre crea un OBRERO.
data class RegistroUiState(
    val nombre: String = "",
    val correo: String = "",
    val clave: String = "",
    val repetir: String = "",
    val errorNombre: String = "",
    val errorCorreo: String = "",
    val errorClave: String = "",
    val errorRepetir: String = "",
    val cargando: Boolean = false,
    val registrado: Boolean = false,
    val mensaje: String = "",
    val mensajeEsError: Boolean = false
)

// Registra una cuenta nueva contra POST /api/auth/registro.
class RegistroViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    constructor() : this(Contenedor.auth)

    private val _uiState = MutableStateFlow(RegistroUiState())
    val uiState: StateFlow<RegistroUiState> = _uiState.asStateFlow()

    // Al escribir se borra el error de ese campo y el mensaje anterior.
    fun actualizarNombre(valor: String) {
        _uiState.update { it.copy(nombre = valor, errorNombre = "", mensaje = "") }
    }

    fun actualizarCorreo(valor: String) {
        _uiState.update { it.copy(correo = valor, errorCorreo = "", mensaje = "") }
    }

    fun actualizarClave(valor: String) {
        _uiState.update { it.copy(clave = valor, errorClave = "", mensaje = "") }
    }

    fun actualizarRepeticion(valor: String) {
        _uiState.update { it.copy(repetir = valor, errorRepetir = "", mensaje = "") }
    }

    // Valida los cuatro campos y pide el alta al backend.
    fun registrar() {
        val estado = _uiState.value
        if (estado.cargando) return

        val errorNombre = CuentaValidacion.errorNombre(estado.nombre)
        val errorCorreo = CuentaValidacion.errorCorreo(estado.correo)
        val errorClave = CuentaValidacion.errorClave(estado.clave)
        val errorRepetir = CuentaValidacion.errorRepeticion(estado.clave, estado.repetir)

        if (errorNombre.isNotEmpty() || errorCorreo.isNotEmpty() ||
            errorClave.isNotEmpty() || errorRepetir.isNotEmpty()
        ) {
            _uiState.update {
                it.copy(
                    errorNombre = errorNombre,
                    errorCorreo = errorCorreo,
                    errorClave = errorClave,
                    errorRepetir = errorRepetir,
                    mensaje = "",
                    mensajeEsError = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, mensaje = "", mensajeEsError = false) }
            try {
                val respuesta = authRepository.registrar(
                    nombre = estado.nombre.trim(),
                    correo = estado.correo.trim(),
                    clave = estado.clave
                )
                // Un usuario nuevo no debe ver la caché de una sesión anterior.
                runCatching { Contenedor.repositorio.limpiarCache() }
                Sesion.iniciar(respuesta.usuario, respuesta.token)
                _uiState.update {
                    it.copy(
                        cargando = false,
                        registrado = true,
                        mensaje = "Cuenta creada. Bienvenido, ${respuesta.usuario.nombre}.",
                        mensajeEsError = false
                    )
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        mensaje = mensajeDeRed(error),
                        mensajeEsError = true
                    )
                }
            }
        }
    }
}
