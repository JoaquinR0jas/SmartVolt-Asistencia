package cl.smartvolt.asistencia.viewmodel.comun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.api.ClimaRepositorio
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Clima
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.util.Fechas
import cl.smartvolt.asistencia.util.Jornada
import cl.smartvolt.asistencia.util.Servidor
import cl.smartvolt.asistencia.datos.sesion.Sesion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Datos que muestra la pantalla de inicio. La faena sale de Room.
data class InicioUiState(
    val cargando: Boolean = true,
    val faena: Faena? = null,
    val jornada: Jornada = Jornada(),
    val pendientes: Int = 0,
    val pendientesTotales: Int = 0,
    val servidorConfigurado: Boolean = true,
    val sincronizando: Boolean = false,
    val mensajeSync: String? = null,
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

    // Usuario de la sesión actual. Sin sesión no se usa una cuenta demo.
    private val workerId = Sesion.usuario?.id.orEmpty()
    private val siteId = Sesion.usuario?.faenaId.orEmpty()

    // Estado que observa la pantalla
    private val _uiState = MutableStateFlow(InicioUiState())
    val uiState: StateFlow<InicioUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Lee la faena, las marcas del trabajador y el clima de la faena desde Room.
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
                        pendientesTotales = repositorio.contarPendientes(),
                        servidorConfigurado = Servidor.configurado(),
                        clima = null,
                        climaCargando = faena != null,
                        climaError = if (faena == null) {
                            "Configura la faena para ver el clima."
                        } else {
                            null
                        },
                        deCache = false,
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
                    it.copy(
                        cargando = false,
                        climaCargando = false,
                        error = error.message ?: "No se pudieron leer los datos locales."
                    )
                }
            }
        }
    }

    // Envía ahora los pendientes al backend opcional y refresca el estado.
    fun sincronizarAhora() {
        if (_uiState.value.sincronizando) return
        viewModelScope.launch {
            _uiState.update { it.copy(sincronizando = true, mensajeSync = null) }
            val resultado = repositorio.sincronizarPendientes()
            _uiState.update {
                it.copy(
                    sincronizando = false,
                    mensajeSync = resultado.mensaje,
                    pendientesTotales = resultado.pendientes
                )
            }
            cargar()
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
