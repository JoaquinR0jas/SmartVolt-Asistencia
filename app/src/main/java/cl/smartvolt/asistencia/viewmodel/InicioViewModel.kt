package cl.smartvolt.asistencia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.CacheObservable
import cl.smartvolt.asistencia.datos.ClimaRepositorio
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.datos.mensajeDeRed
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Clima
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.util.Fechas
import cl.smartvolt.asistencia.util.Jornada
import cl.smartvolt.asistencia.util.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Indica si la última lectura salió de la caché local de Room.
fun Repositorio.leyoDeCache(): Boolean =
    (this as? CacheObservable)?.usandoCache?.value == true

// Datos que muestra la pantalla de inicio. La faena es null hasta que el
// administrador la configura; así no mostramos una faena de ejemplo falsa.
data class InicioUiState(
    val cargando: Boolean = true,
    val faena: Faena? = null,
    val jornada: Jornada = Jornada(),
    val pendientes: Int = 0,
    val clima: Clima? = null,
    val climaCargando: Boolean = false,
    val climaError: String? = null,
    val deCache: Boolean = false,
    val error: String? = null
)

// Junta las marcas de hoy, la faena activa y el clima de Open-Meteo.
class InicioViewModel(
    private val repositorio: Repositorio,
    private val climaRepositorio: ClimaRepositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio, Contenedor.clima)

    // Usuario de la sesión actual
    private val workerId = Sesion.usuario?.id ?: Asistencia.WORKER_ID
    private val siteId = Sesion.usuario?.faenaId ?: Asistencia.SITE_ID

    // Estado que observa la pantalla
    private val _uiState = MutableStateFlow(InicioUiState())
    val uiState: StateFlow<InicioUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Pide la faena, las marcas del trabajador y el clima de la faena. Se vuelve
    // a llamar al reintentar o al tocar el botón de actualizar.
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                // Sin faena configurada no inventamos coordenadas ni clima.
                val faena = repositorio.obtenerFaena(siteId)
                val marcas = repositorio.listarAsistencias(siteId = null, workerId = workerId)
                val deHoy = marcas.filter { Fechas.esHoy(it.timestampMillis) }
                _uiState.update {
                    it.copy(
                        cargando = false,
                        faena = faena,
                        jornada = Fechas.estadoJornada(marcas),
                        pendientes = deHoy.count { marca ->
                            marca.syncState == Asistencia.PENDING_SYNC
                        },
                        clima = null,
                        climaCargando = faena != null,
                        climaError = if (faena == null) {
                            "Configura la faena para ver el clima."
                        } else {
                            null
                        },
                        deCache = repositorio.leyoDeCache(),
                        error = null
                    )
                }
                // El clima se pide aparte para no bloquear la pantalla y solo si
                // existe una faena real con coordenadas.
                if (faena != null) {
                    cargarClima(faena.latitude, faena.longitude)
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(cargando = false, climaCargando = false, error = mensajeDeRed(error))
                }
            }
        }
    }

    // Carga el clima en su propia corrutina y actualiza solo esa tarjeta.
    private fun cargarClima(latitud: Double, longitud: Double) {
        viewModelScope.launch {
            val clima = runCatching {
                climaRepositorio.obtener(latitud, longitud)
            }.getOrNull()
            _uiState.update {
                it.copy(
                    clima = clima,
                    climaCargando = false,
                    climaError = if (clima == null) "No se pudo cargar el clima." else null
                )
            }
        }
    }
}
