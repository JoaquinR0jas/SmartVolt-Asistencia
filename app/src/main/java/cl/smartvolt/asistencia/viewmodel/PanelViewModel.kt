package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.faenaPorDefecto
import cl.smartvolt.asistencia.util.Fechas
import cl.smartvolt.asistencia.util.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Datos del panel de faena
data class PanelUiState(
    val faena: Faena = faenaPorDefecto(),
    val marcasHoy: List<Asistencia> = emptyList(),
    val nombres: Map<String, String> = emptyMap(),
    val totalTrabajadores: Int = 0,
    val presentes: Int = 0,
    val conSalida: Int = 0,
    val pendientes: Int = 0,
    val cargando: Boolean = true,
    val deCache: Boolean = false,
    val error: String? = null
)

// Calcula presentes, salidas y pendientes del día con una carga puntual
class PanelViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    // Faena de la sesión actual
    private val siteId = Sesion.usuario?.faenaId.orEmpty()

    private val _uiState = MutableStateFlow(PanelUiState())
    val uiState: StateFlow<PanelUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Trae las marcas de la faena y recalcula los contadores del día
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val faena = repositorio.obtenerFaena(siteId) ?: faenaPorDefecto()
                val marcas = repositorio.listarAsistencias(siteId = siteId, workerId = null)
                // El capataz no puede listar todos los usuarios: usa su cuadrilla.
                val usuarios = if (Sesion.usuario?.rol == Rol.CAPATAZ) {
                    val capatazId = Sesion.usuario?.id
                    if (capatazId.isNullOrBlank()) {
                        emptyList()
                    } else {
                        runCatching { repositorio.listarCuadrilla(capatazId) }
                            .getOrDefault(emptyList())
                    }
                } else {
                    runCatching { repositorio.listarUsuarios() }
                        .getOrDefault(emptyList())
                }
                val nombres = usuarios.associate { it.id to it.nombre }
                val hoy = marcas.filter { Fechas.esHoy(it.timestampMillis) }
                val ultimas = hoy.groupBy { it.workerId }
                    .mapValues { (_, lista) -> lista.maxByOrNull { it.timestampMillis } }

                _uiState.update {
                    it.copy(
                        cargando = false,
                        faena = faena,
                        marcasHoy = hoy.sortedBy { marca -> marca.timestampMillis },
                        nombres = nombres,
                        totalTrabajadores = ultimas.size,
                        presentes = ultimas.values.count { marca ->
                            marca?.type == Asistencia.TYPE_CHECK_IN
                        },
                        conSalida = ultimas.values.count { marca ->
                            marca?.type == Asistencia.TYPE_CHECK_OUT
                        },
                        pendientes = hoy.count { marca ->
                            marca.syncState == Asistencia.PENDING_SYNC
                        },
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
                        error = error.message ?: "No se pudo leer el panel local."
                    )
                }
            }
        }
    }
}
