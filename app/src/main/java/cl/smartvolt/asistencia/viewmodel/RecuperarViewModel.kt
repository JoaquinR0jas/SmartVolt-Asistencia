package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.mensajeDeRed
import cl.smartvolt.asistencia.util.CuentaValidacion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado de la pantalla de recuperación de contraseña.
data class RecuperarUiState(
    val correo: String = "",
    val errorCorreo: String = "",
    val cargando: Boolean = false,
    val claveTemporal: String? = null,
    val mensaje: String = "",
    val mensajeEsError: Boolean = false
)

// Pide una clave temporal a POST /api/auth/recuperar y la muestra para la demo.
class RecuperarViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    constructor() : this(Contenedor.auth)

    private val _uiState = MutableStateFlow(RecuperarUiState())
    val uiState: StateFlow<RecuperarUiState> = _uiState.asStateFlow()

    // Al cambiar el correo se borra la clave temporal y el mensaje anterior para
    // no dejar visible la clave que se pidió para otra cuenta.
    fun actualizarCorreo(valor: String) {
        _uiState.update {
            it.copy(
                correo = valor,
                errorCorreo = "",
                claveTemporal = null,
                mensaje = "",
                mensajeEsError = false
            )
        }
    }

    // Valida el correo y consulta el backend para pedir la clave temporal.
    fun enviar() {
        val estado = _uiState.value
        if (estado.cargando) return

        val errorCorreo = CuentaValidacion.errorCorreo(estado.correo)
        if (errorCorreo.isNotEmpty()) {
            _uiState.update {
                it.copy(errorCorreo = errorCorreo, mensaje = "", mensajeEsError = false)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(cargando = true, mensaje = "", mensajeEsError = false, claveTemporal = null)
            }
            try {
                val respuesta = authRepository.recuperar(estado.correo.trim())
                _uiState.update {
                    it.copy(
                        cargando = false,
                        claveTemporal = respuesta.claveTemporal,
                        mensaje = respuesta.mensaje.ifBlank {
                            "Si el correo está registrado, recibirás una clave temporal."
                        },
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
