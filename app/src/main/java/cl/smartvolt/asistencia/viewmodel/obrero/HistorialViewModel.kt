package cl.smartvolt.asistencia.viewmodel.obrero

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.datos.sesion.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Datos de la pantalla de historial
data class HistorialUiState(
    val cargando: Boolean = true,
    val marcas: List<Asistencia> = emptyList(),
    val encabezado: String = "",
    val deCache: Boolean = false,
    val error: String? = null
)

// Entrega las marcas según el rol de la sesión con una carga puntual
class HistorialViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    private val usuario = Sesion.usuario

    // Identificadores de la sesión
    private val workerId = usuario?.id.orEmpty()
    private val siteId = usuario?.faenaId.orEmpty()
    private val esTrabajador = usuario?.rol == Rol.OBRERO

    private val _uiState = MutableStateFlow(
        HistorialUiState(encabezado = encabezadoInicial())
    )
    val uiState: StateFlow<HistorialUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // el trabajador ve solo sus marcas, el resto ve toda la faena
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val marcas = if (esTrabajador) {
                    repositorio.listarAsistencias(siteId = null, workerId = workerId)
                } else {
                    repositorio.listarAsistencias(siteId = siteId, workerId = null)
                }
                val encabezado = if (esTrabajador) {
                    "Trabajador ${usuario?.nombre ?: workerId}"
                } else {
                    val faena = repositorio.obtenerFaena(siteId)
                    "${usuario?.rol?.etiqueta ?: "Faena"} - ${faena?.name ?: siteId}"
                }
                _uiState.update {
                    it.copy(
                        cargando = false,
                        marcas = marcas,
                        encabezado = encabezado,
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
                        error = error.message ?: "No se pudo leer el historial local."
                    )
                }
            }
        }
    }

    // Texto del encabezado mientras llega la respuesta
    private fun encabezadoInicial(): String = if (esTrabajador) {
        "Trabajador ${usuario?.nombre ?: workerId}"
    } else {
        "${usuario?.rol?.etiqueta ?: "Faena"} - $siteId"
    }
}
