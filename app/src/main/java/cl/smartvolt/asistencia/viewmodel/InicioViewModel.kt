package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.datos.mensajeDeRed
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.faenaPorDefecto
import cl.smartvolt.asistencia.util.Fechas
import cl.smartvolt.asistencia.util.Jornada
import cl.smartvolt.asistencia.util.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Datos que muestra la pantalla de inicio
data class InicioUiState(
    val cargando: Boolean = true,
    val faena: Faena = faenaPorDefecto(),
    val jornada: Jornada = Jornada(),
    val pendientes: Int = 0,
    val error: String? = null
)

// Junta las marcas de hoy y la faena activa con una carga puntual al servidor
class InicioViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    // Trabajador de la sesion actual
    private val workerId = Sesion.cuenta?.workerId ?: Asistencia.WORKER_ID
    private val siteId = Sesion.cuenta?.siteId ?: Asistencia.SITE_ID

    // Estado que observa la pantalla
    private val _uiState = MutableStateFlow(InicioUiState())
    val uiState: StateFlow<InicioUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Pide la faena y las marcas del trabajador. Se vuelve a llamar al reintentar
    // o al deslizar el botón de actualizar.
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val faena = repositorio.obtenerFaena(siteId) ?: faenaPorDefecto()
                val marcas = repositorio.listarAsistencias(siteId = null, workerId = workerId)
                _uiState.update {
                    it.copy(
                        cargando = false,
                        faena = faena,
                        jornada = Fechas.estadoJornada(marcas),
                        pendientes = marcas.count { marca ->
                            marca.syncState == Asistencia.PENDING_SYNC
                        },
                        error = null
                    )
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
}
