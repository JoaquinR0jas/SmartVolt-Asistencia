package cl.smartvolt.asistencia.viewmodel.compartido

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.MonthlyReport
import cl.smartvolt.asistencia.modelo.MonthlyReportCalculator
import cl.smartvolt.asistencia.modelo.faenaPorDefecto
import cl.smartvolt.asistencia.datos.sesion.Sesion
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Mes y reporte que se muestra en pantalla
data class ReporteUiState(
    val mes: YearMonth = YearMonth.now(),
    val reporte: MonthlyReport? = null,
    val cargando: Boolean = true,
    val siteName: String = "",
    val deCache: Boolean = false,
    val error: String? = null
)

// Arma el reporte mensual de la faena con los datos locales de Room
class ReporteViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    private val siteId = Sesion.usuario?.faenaId.orEmpty()

    private val _uiState = MutableStateFlow(ReporteUiState())
    val uiState: StateFlow<ReporteUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Cambia al mes anterior y limpia el reporte anterior mientras carga
    fun mesAnterior() {
        _uiState.update {
            it.copy(mes = it.mes.minusMonths(1), reporte = null, cargando = true)
        }
        cargar()
    }

    // Avanza un mes solo si no pasa del mes actual
    fun mesSiguiente() {
        if (_uiState.value.mes >= YearMonth.now()) return
        _uiState.update {
            it.copy(mes = it.mes.plusMonths(1), reporte = null, cargando = true)
        }
        cargar()
    }

    // Junta marcas y solicitudes y arma el reporte
    fun cargar() {
        val mes = _uiState.value.mes
        // el reporte se arma al vuelo juntando marcas y solicitudes del mes
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val asistencias = repositorio.listarAsistencias(siteId = siteId, workerId = null)
                val solicitudes = repositorio.listarSolicitudes(siteId = siteId, workerId = null)
                val faena = repositorio.obtenerFaena(siteId)
                val usuarios = runCatching { repositorio.listarUsuarios() }
                    .getOrDefault(emptyList())
                val nombres = usuarios.associate { it.id to it.nombre }

                val reporte = MonthlyReportCalculator.build(
                    events = asistencias,
                    approvals = solicitudes,
                    month = mes,
                    nameOf = { workerId -> nombres[workerId] ?: workerId }
                )

                if (_uiState.value.mes == mes) {
                    _uiState.update {
                        it.copy(
                            reporte = reporte,
                            cargando = false,
                            siteName = faena?.name ?: "Faena no configurada",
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
                        error = error.message ?: "No se pudo armar el reporte local."
                    )
                }
            }
        }
    }
}
