package cl.smartvolt.asistencia.viewmodel.capataz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.datos.sesion.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado de la cuadrilla del capataz.
data class CuadrillaUiState(
    val obreros: List<Usuario> = emptyList(),
    val ultimasMarcas: Map<String, Long> = emptyMap(),
    val cargando: Boolean = true,
    val deCache: Boolean = false,
    val error: String? = null
)

// Carga los obreros asignados al capataz y, si se puede, su última marca.
class CuadrillaViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    private val capatazId = Sesion.usuario?.id
    private val siteId = Sesion.usuario?.faenaId.orEmpty()

    private val _uiState = MutableStateFlow(CuadrillaUiState())
    val uiState: StateFlow<CuadrillaUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Carga la cuadrilla por id de capataz y las marcas de la faena para poder
    // mostrar la última marca de cada obrero. Si las marcas fallan, igual
    // mostramos la lista de obreros.
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val id = capatazId
                if (id.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            obreros = emptyList(),
                            error = "No hay una sesión de capataz activa."
                        )
                    }
                    return@launch
                }

                val obreros = repositorio.listarCuadrilla(id)
                // Solo las marcas de esta faena; si falla, la lista igual se muestra.
                val marcas = runCatching {
                    repositorio.listarAsistencias(siteId = siteId, workerId = null)
                }.getOrDefault(emptyList())
                val ultimas = marcas.groupBy { it.workerId }
                    .mapValues { (_, lista) ->
                        lista.maxOfOrNull { it.timestampMillis } ?: 0L
                    }
                    .filterValues { it > 0L }

                _uiState.update {
                    it.copy(
                        cargando = false,
                        obreros = obreros,
                        ultimasMarcas = ultimas,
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
                        error = error.message ?: "No se pudo leer la cuadrilla local."
                    )
                }
            }
        }
    }
}
