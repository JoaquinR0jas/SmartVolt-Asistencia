package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.datos.mensajeDeRed
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.WorkerRole
import cl.smartvolt.asistencia.util.Sesion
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
    val error: String? = null
)

// Entrega las marcas segun el rol de la sesion con una carga puntual
class HistorialViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    private val cuenta = Sesion.cuenta

    // Identificadores de la sesion
    private val workerId = cuenta?.workerId ?: Asistencia.WORKER_ID
    private val siteId = cuenta?.siteId ?: Asistencia.SITE_ID
    private val esTrabajador = cuenta?.role == WorkerRole.WORKER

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
                    "Trabajador $workerId"
                } else {
                    val faena = repositorio.obtenerFaena(siteId)
                    "${cuenta?.roleLabel ?: "Faena"} - ${faena?.name ?: siteId}"
                }
                _uiState.update {
                    it.copy(cargando = false, marcas = marcas, encabezado = encabezado, error = null)
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(cargando = false, error = mensajeDeRed(error))
                }
            }
        }
    }

    // Texto del encabezado mientras llega la respuesta
    private fun encabezadoInicial(): String = if (esTrabajador) {
        "Trabajador $workerId"
    } else {
        "${cuenta?.roleLabel ?: "Faena"} - $siteId"
    }
}
