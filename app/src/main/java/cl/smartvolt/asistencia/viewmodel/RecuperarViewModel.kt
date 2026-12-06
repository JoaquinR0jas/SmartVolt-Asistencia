package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.Repositorio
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

// Recuperación local: no hay correo real. Se indica que el administrador debe
// restablecer la clave desde Usuarios.
class RecuperarViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    constructor() : this(Contenedor.repositorio)

    private val _uiState = MutableStateFlow(RecuperarUiState())
    val uiState: StateFlow<RecuperarUiState> = _uiState.asStateFlow()

    // Al cambiar el correo se borra el mensaje anterior.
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

    // Valida el correo y muestra la indicación local.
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
                val mensaje = repositorio.solicitarRecuperacion(estado.correo.trim())
                _uiState.update {
                    it.copy(
                        cargando = false,
                        mensaje = mensaje,
                        mensajeEsError = false
                    )
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        mensaje = "No se pudo consultar la cuenta. Intenta de nuevo.",
                        mensajeEsError = true
                    )
                }
            }
        }
    }
}
