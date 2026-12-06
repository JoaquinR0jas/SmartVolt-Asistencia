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

// Datos editables del perfil. La clave es opcional: solo se cambia si se escribe.
data class PerfilUiState(
    val nombre: String = "",
    val correo: String = "",
    val clave: String = "",
    val errorNombre: String = "",
    val errorCorreo: String = "",
    val errorClave: String = "",
    val cargando: Boolean = false,
    val guardado: Boolean = false,
    val mensaje: String = "",
    val mensajeEsError: Boolean = false
)

// Actualiza nombre, correo y clave con PUT /api/auth/perfil y refresca Sesion.
class PerfilViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    constructor() : this(Contenedor.auth)

    private val _uiState = MutableStateFlow(
        PerfilUiState(
            nombre = Sesion.usuario?.nombre.orEmpty(),
            correo = Sesion.usuario?.correo.orEmpty()
        )
    )
    val uiState: StateFlow<PerfilUiState> = _uiState.asStateFlow()

    // Cada cambio borra su error y el mensaje anterior para no confundir.
    fun actualizarNombre(valor: String) {
        _uiState.update { it.copy(nombre = valor, errorNombre = "", mensaje = "") }
    }

    fun actualizarCorreo(valor: String) {
        _uiState.update { it.copy(correo = valor, errorCorreo = "", mensaje = "") }
    }

    // La clave es opcional: si queda vacía el backend mantiene la actual.
    fun actualizarClave(valor: String) {
        _uiState.update { it.copy(clave = valor, errorClave = "", mensaje = "") }
    }

    // Valida, guarda en el backend y deja el usuario nuevo en la sesión.
    fun guardar() {
        val estado = _uiState.value
        if (estado.cargando) return

        val errorNombre = CuentaValidacion.errorNombre(estado.nombre)
        val errorCorreo = CuentaValidacion.errorCorreo(estado.correo)
        val errorClave = if (estado.clave.isBlank()) "" else CuentaValidacion.errorClave(estado.clave)

        if (errorNombre.isNotEmpty() || errorCorreo.isNotEmpty() || errorClave.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    errorNombre = errorNombre,
                    errorCorreo = errorCorreo,
                    errorClave = errorClave,
                    mensaje = "",
                    mensajeEsError = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(cargando = true, mensaje = "", mensajeEsError = false, guardado = false)
            }
            try {
                val actualizado = authRepository.actualizarPerfil(
                    nombre = estado.nombre.trim(),
                    correo = estado.correo.trim(),
                    clave = estado.clave
                )
                // Avisa al flujo de Sesion para que el encabezado y Gestión
                // muestren el nombre nuevo sin reiniciar la app.
                Sesion.actualizarUsuario(actualizado)
                _uiState.update {
                    it.copy(
                        cargando = false,
                        guardado = true,
                        clave = "",
                        mensaje = "Perfil actualizado.",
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
