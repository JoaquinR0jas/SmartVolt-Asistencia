package cl.smartvolt.asistencia.viewmodel.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.NuevoUsuario
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.datos.sesion.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado de la gestión de usuarios del administrador.
data class UsuariosUiState(
    val usuarios: List<Usuario> = emptyList(),
    val cargando: Boolean = true,
    val deCache: Boolean = false,
    val error: String? = null,
    val filtroRol: Rol? = null,
    val nombre: String = "",
    val correo: String = "",
    val clave: String = "",
    val rol: Rol = Rol.OBRERO,
    val capatazId: String? = null,
    val errorNombre: String = "",
    val errorCorreo: String = "",
    val errorClave: String = "",
    val errorCapataz: String = "",
    val guardando: Boolean = false,
    val mensaje: String? = null,
    val mensajeEsError: Boolean = false
) {
    // Los capataces se asignan como jefe de un obrero.
    val capataces: List<Usuario>
        get() = usuarios.filter { it.rol == Rol.CAPATAZ && it.activo }

    // Lista que respeta el filtro por rol de la pantalla.
    val visibles: List<Usuario>
        get() = filtroRol?.let { rol -> usuarios.filter { it.rol == rol } } ?: usuarios
}

// Lista, crea, desactiva y restablece claves de usuarios en Room.
class UsuariosViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    private val _uiState = MutableStateFlow(UsuariosUiState())
    val uiState: StateFlow<UsuariosUiState> = _uiState.asStateFlow()

    private val formatoCorreo = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    init {
        cargar()
    }

    // Trae todos los usuarios para listarlos y resolver nombres de capataces.
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val usuarios = repositorio.listarUsuarios()
                _uiState.update {
                    it.copy(
                        cargando = false,
                        usuarios = usuarios,
                        deCache = false,
                        error = null
                    )
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        error = error.message ?: "No se pudieron leer los usuarios locales."
                    )
                }
            }
        }
    }

    // Cada actualizar limpia el error de ese campo y el mensaje general.
    fun actualizarNombre(valor: String) {
        _uiState.update { it.copy(nombre = valor, errorNombre = "", mensaje = null) }
    }

    fun actualizarCorreo(valor: String) {
        _uiState.update { it.copy(correo = valor, errorCorreo = "", mensaje = null) }
    }

    fun actualizarClave(valor: String) {
        _uiState.update { it.copy(clave = valor, errorClave = "", mensaje = null) }
    }

    // Regla simple: solo un OBRERO lleva capataz. Si cambia a otro rol se limpia.
    fun seleccionarRol(valor: Rol) {
        _uiState.update {
            it.copy(
                rol = valor,
                capatazId = if (valor == Rol.OBRERO) it.capatazId else null,
                errorCapataz = "",
                mensaje = null
            )
        }
    }

    fun seleccionarCapataz(id: String?) {
        _uiState.update { it.copy(capatazId = id, errorCapataz = "", mensaje = null) }
    }

    // El filtro es solo visual: no vuelve a leer la base.
    fun filtrarPorRol(valor: Rol?) {
        _uiState.update { it.copy(filtroRol = valor) }
    }

    // Valida el formulario y crea un OBRERO o CAPATAZ local.
    fun crear() {
        val estado = _uiState.value
        if (estado.guardando) return

        val nombre = estado.nombre.trim()
        val correo = estado.correo.trim()
        val errorNombre = when {
            nombre.isBlank() -> "Ingresa el nombre."
            nombre.length < 3 -> "El nombre debe tener al menos 3 caracteres."
            nombre.length > 80 -> "El nombre no puede superar los 80 caracteres."
            else -> ""
        }
        val errorCorreo = when {
            correo.isBlank() -> "Ingresa el correo."
            !formatoCorreo.matches(correo) -> "El correo no tiene un formato válido."
            else -> ""
        }
        val errorClave = when {
            estado.clave.isBlank() -> "Ingresa una clave."
            estado.clave.length < 6 -> "La clave debe tener al menos 6 caracteres."
            else -> ""
        }
        val errorCapataz = if (estado.rol == Rol.OBRERO && estado.capatazId.isNullOrBlank()) {
            "Selecciona el capataz del obrero."
        } else {
            ""
        }

        if (errorNombre.isNotEmpty() || errorCorreo.isNotEmpty() ||
            errorClave.isNotEmpty() || errorCapataz.isNotEmpty()
        ) {
            _uiState.update {
                it.copy(
                    errorNombre = errorNombre,
                    errorCorreo = errorCorreo,
                    errorClave = errorClave,
                    errorCapataz = errorCapataz,
                    mensaje = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(guardando = true, mensaje = null) }
            try {
                repositorio.crearUsuario(
                    NuevoUsuario(
                        nombre = nombre,
                        correo = correo,
                        clave = estado.clave,
                        rol = estado.rol.name,
                        capatazId = if (estado.rol == Rol.OBRERO) estado.capatazId else null
                    )
                )
                _uiState.update {
                    it.copy(
                        guardando = false,
                        nombre = "",
                        correo = "",
                        clave = "",
                        rol = Rol.OBRERO,
                        capatazId = null,
                        errorNombre = "",
                        errorCorreo = "",
                        errorClave = "",
                        errorCapataz = "",
                        mensaje = "Usuario creado.",
                        mensajeEsError = false
                    )
                }
                cargar()
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        guardando = false,
                        mensaje = error.message ?: "No se pudo crear el usuario.",
                        mensajeEsError = true
                    )
                }
            }
        }
    }

    // Baja lógica: el usuario queda inactivo y no puede iniciar sesión.
    fun desactivar(id: String) {
        // El administrador no puede desactivar su propia cuenta, porque perdería
        // el acceso de inmediato. El aviso queda visible en la pantalla.
        if (id == Sesion.usuario?.id) {
            _uiState.update {
                it.copy(
                    mensaje = "No puedes desactivar tu propia cuenta de administrador.",
                    mensajeEsError = true
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                repositorio.desactivarUsuario(id)
                _uiState.update {
                    it.copy(mensaje = "Usuario desactivado.", mensajeEsError = false)
                }
                cargar()
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        mensaje = error.message ?: "No se pudo desactivar el usuario.",
                        mensajeEsError = true
                    )
                }
            }
        }
    }

    // Restablece la clave local de cualquier cuenta. Es la vía de recuperación
    // que reemplaza al correo, que queda fuera de esta etapa.
    fun restablecerClave(id: String, nuevaClave: String) {
        if (nuevaClave.length < 6) {
            _uiState.update {
                it.copy(
                    mensaje = "La clave temporal debe tener al menos 6 caracteres.",
                    mensajeEsError = true
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                val hecho = repositorio.restablecerClave(id, nuevaClave)
                _uiState.update {
                    it.copy(
                        mensaje = if (hecho) {
                            "Clave temporal restablecida."
                        } else {
                            "No se pudo restablecer la clave."
                        },
                        mensajeEsError = !hecho
                    )
                }
                cargar()
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        mensaje = error.message ?: "No se pudo restablecer la clave.",
                        mensajeEsError = true
                    )
                }
            }
        }
    }

    fun limpiarMensaje() {
        _uiState.update { it.copy(mensaje = null) }
    }
}
