package cl.smartvolt.asistencia.viewmodel.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.datos.sesion.Sesion
import cl.smartvolt.asistencia.util.Ubicacion
import cl.smartvolt.asistencia.util.Validaciones
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Datos del formulario de la faena
data class FaenaUiState(
    val nombre: String = "",
    val direccion: String = "",
    val radio: String = "",
    val latitud: String = "",
    val longitud: String = "",
    val errores: Validaciones.ErroresFaena = Validaciones.ErroresFaena(),
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val ubicacionEnCurso: Boolean = false,
    val mensaje: String? = null,
    val guardado: Boolean = false,
    val deCache: Boolean = false,
    val error: String? = null
) {
    val latitudPreview: Double? get() = latitud.replace(',', '.').toDoubleOrNull()
    val longitudPreview: Double? get() = longitud.replace(',', '.').toDoubleOrNull()
}

// acá se edita la faena, o sea el lugar y el radio donde se puede marcar
class FaenaViewModel(
    application: Application,
    private val repositorio: Repositorio,
    private val ubicacion: Ubicacion = Ubicacion(application)
) : AndroidViewModel(application) {

    // Constructor que usa viewModel() en Compose.
    constructor(application: Application) : this(application, Contenedor.repositorio)

    private val siteId = Sesion.usuario?.faenaId.orEmpty()

    private val _uiState = MutableStateFlow(FaenaUiState())
    val uiState: StateFlow<FaenaUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Trae la faena guardada. Si no existe, deja el formulario vacío.
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val faena = repositorio.obtenerFaena(siteId)
                _uiState.update {
                    if (faena == null) {
                        it.copy(
                            nombre = "",
                            direccion = "",
                            radio = "",
                            latitud = "",
                            longitud = "",
                            cargando = false,
                            deCache = false,
                            mensaje = "Faena no configurada. Completa los datos para crearla.",
                            error = null
                        )
                    } else {
                        it.copy(
                            nombre = faena.name,
                            direccion = faena.address,
                            radio = faena.radiusMeters.toString(),
                            latitud = formato(faena.latitude),
                            longitud = formato(faena.longitude),
                            cargando = false,
                            deCache = false,
                            error = null
                        )
                    }
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        error = error.message ?: "No se pudo leer la faena local."
                    )
                }
            }
        }
    }

    // Actualiza el nombre y limpia su error
    fun onNombre(valor: String) = actualizar { copy(nombre = valor, errores = errores.copy(name = "")) }

    // Actualiza la direccion y limpia su error
    fun onDireccion(valor: String) =
        actualizar { copy(direccion = valor, errores = errores.copy(address = "")) }

    // Solo acepta numeros en el radio
    fun onRadio(valor: String) {
        if (!valor.all { it.isDigit() }) return
        actualizar { copy(radio = valor, errores = errores.copy(radiusMeters = "")) }
    }

    // Actualiza la latitud
    fun onLatitud(valor: String) =
        actualizar { copy(latitud = valor, errores = errores.copy(latitude = "")) }

    // Actualiza la longitud
    fun onLongitud(valor: String) =
        actualizar { copy(longitud = valor, errores = errores.copy(longitude = "")) }

    // Rellena las coordenadas con el GPS del telefono
    fun usarUbicacionActual() {
        if (_uiState.value.ubicacionEnCurso) return

        // botón para rellenar latitud y longitud con el GPS actual
        viewModelScope.launch {
            _uiState.update { it.copy(ubicacionEnCurso = true, mensaje = null) }
            try {
                val lectura = ubicacion.obtener()
                if (lectura.latitude != null && lectura.longitude != null &&
                    lectura.estado == cl.smartvolt.asistencia.util.EstadoUbicacion.LISTA
                ) {
                    _uiState.update {
                        it.copy(
                            latitud = formato(lectura.latitude),
                            longitud = formato(lectura.longitude),
                            errores = it.errores.copy(latitude = "", longitude = ""),
                            mensaje = "Se usó la ubicación actual del teléfono."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(mensaje = "No se pudo leer la ubicación. Revisa permisos y GPS.")
                    }
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update { it.copy(mensaje = "No se pudo leer la ubicación.") }
            } finally {
                _uiState.update { it.copy(ubicacionEnCurso = false) }
            }
        }
    }

    // Valida y guarda la faena en Room; después se envía con PUT.
    fun guardar() {
        val estado = _uiState.value
        if (estado.guardando) return

        // si la validación falla no tocamos la base, solo mostramos los errores
        when (val resultado = Validaciones.validarFaena(
            name = estado.nombre,
            address = estado.direccion,
            radiusMeters = estado.radio,
            latitude = estado.latitud,
            longitude = estado.longitud
        )) {
            is Validaciones.ResultadoFaena.Invalida ->
                _uiState.update { it.copy(errores = resultado.errores, mensaje = null) }

            is Validaciones.ResultadoFaena.Valida -> {
                viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            guardando = true,
                            errores = Validaciones.ErroresFaena(),
                            mensaje = null,
                            error = null
                        )
                    }
                    try {
                        val anterior = repositorio.obtenerFaena(siteId)
                            ?: Faena(
                                siteId = siteId,
                                name = "",
                                address = "",
                                latitude = 0.0,
                                longitude = 0.0,
                                radiusMeters = 0
                            )
                        val datos = resultado.datos
                        repositorio.guardarFaena(
                            anterior.copy(
                                name = datos.name,
                                address = datos.address,
                                latitude = datos.latitude,
                                longitude = datos.longitude,
                                radiusMeters = datos.radiusMeters,
                                perimeterVersion = anterior.perimeterVersion + 1
                            )
                        )
                        _uiState.update {
                            it.copy(
                                guardando = false,
                                guardado = true,
                                mensaje = "Faena actualizada. Se enviará al servidor cuando haya red."
                            )
                        }
                        // Refresca los datos guardados en Room.
                        cargar()
                    } catch (cancelado: CancellationException) {
                        throw cancelado
                    } catch (error: Exception) {
                        _uiState.update {
                            it.copy(
                                guardando = false,
                                mensaje = "No se pudo guardar la faena. Intenta de nuevo.",
                                error = error.message
                            )
                        }
                    }
                }
            }
        }
    }

    // Aplica un cambio y limpia el mensaje anterior
    private fun actualizar(cambio: FaenaUiState.() -> FaenaUiState) {
        _uiState.update { it.cambio().copy(mensaje = null) }
    }

    // Formatea las coordenadas con seis decimales
    private fun formato(valor: Double): String = String.format(Locale.US, "%.6f", valor)
}
