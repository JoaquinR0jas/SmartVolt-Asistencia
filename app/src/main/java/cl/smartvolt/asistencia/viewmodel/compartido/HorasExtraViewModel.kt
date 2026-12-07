package cl.smartvolt.asistencia.viewmodel.compartido

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.datos.sesion.Sesion
import cl.smartvolt.asistencia.util.Validaciones
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Errores, mensajes y solicitudes del formulario de horas extra
data class HorasExtraUiState(
    val errores: Validaciones.ErroresHoraExtra = Validaciones.ErroresHoraExtra(),
    val mensaje: String? = null,
    val guardando: Boolean = false,
    val cargando: Boolean = true,
    val error: String? = null,
    val deCache: Boolean = false,
    val solicitudes: List<SolicitudHoraExtra> = emptyList()
)

// Crea, aprueba y rechaza solicitudes de horas extra contra el microservicio
class HorasExtraViewModel(
    private val repositorio: Repositorio
) : ViewModel() {

    // Constructor sin argumentos para que viewModel() siga funcionando en Compose.
    constructor() : this(Contenedor.repositorio)

    private val usuario = Sesion.usuario

    private val workerId = usuario?.id.orEmpty()
    private val siteId = usuario?.faenaId.orEmpty()
    private val esAdmin = usuario?.rol == Rol.ADMIN

    // Evita solicitudes duplicadas por doble toque y decisiones simultáneas
    // sobre la misma solicitud.
    private var enviando = false
    private val decisionesEnCurso = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(HorasExtraUiState())
    val uiState: StateFlow<HorasExtraUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // El admin ve toda la faena, el obrero solo lo suyo.
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val solicitudes = if (esAdmin) {
                    repositorio.listarSolicitudes(siteId = siteId, workerId = null)
                } else {
                    repositorio.listarSolicitudes(siteId = null, workerId = workerId)
                }
                _uiState.update {
                    it.copy(
                        cargando = false,
                        solicitudes = solicitudes,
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
                        error = error.message ?: "No se pudieron leer las solicitudes locales."
                    )
                }
            }
        }
    }

    // Valida y guarda una solicitud nueva
    fun solicitar(fecha: LocalDate?, desde: String, hasta: String, motivo: String) {
        // el obrero es el único que puede crear solicitudes
        if (usuario?.rol != Rol.OBRERO) {
            _uiState.update { it.copy(mensaje = "Solo el obrero puede crear una solicitud.") }
            return
        }
        if (enviando || _uiState.value.guardando) return
        if (workerId.isBlank() || siteId.isBlank()) {
            _uiState.update {
                it.copy(mensaje = "No hay una sesión activa. Vuelve a iniciar sesión.")
            }
            return
        }

        when (val resultado = Validaciones.validarHoraExtra(fecha, desde, hasta, motivo)) {
            is Validaciones.ResultadoHoraExtra.Invalida ->
                _uiState.update { it.copy(errores = resultado.errores, mensaje = null) }

            is Validaciones.ResultadoHoraExtra.Valida -> {
                enviando = true
                _uiState.update { it.copy(guardando = true, mensaje = null, error = null) }
                viewModelScope.launch {
                    try {
                        val datos = resultado.datos
                        repositorio.crearSolicitud(
                            SolicitudHoraExtra(
                                approvalId = "OT-${UUID.randomUUID()}",
                                workerId = workerId,
                                siteId = siteId,
                                dateMillis = datos.date.atStartOfDay(java.time.ZoneOffset.UTC)
                                    .toInstant().toEpochMilli(),
                                authorizedStartMillis = datos.startMillis,
                                authorizedEndMillis = datos.endMillis,
                                approverRole = Rol.ADMIN.name,
                                approverId = "",
                                status = SolicitudHoraExtra.PENDIENTE,
                                reason = datos.reason
                            )
                        )
                        _uiState.update {
                            it.copy(
                                guardando = false,
                                errores = Validaciones.ErroresHoraExtra(),
                                mensaje = "Solicitud guardada en el teléfono. " +
                                    "Queda pendiente de sincronizar."
                            )
                        }
                        // La lista se recarga desde Room después de guardar.
                        cargar()
                    } catch (cancelado: CancellationException) {
                        throw cancelado
                    } catch (error: Exception) {
                        _uiState.update {
                            it.copy(
                                guardando = false,
                                mensaje = "No se pudo guardar la solicitud. Intenta de nuevo.",
                                error = error.message
                            )
                        }
                    } finally {
                        enviando = false
                    }
                }
            }
        }
    }

    // Aprueba una solicitud pendiente
    fun aprobar(approvalId: String) {
        if (usuario?.rol != Rol.ADMIN) return
        decidir(approvalId, SolicitudHoraExtra.APROBADA, null, "Solicitud aprobada.")
    }

    // Rechaza una solicitud con un motivo
    fun rechazar(approvalId: String, motivo: String) {
        if (usuario?.rol != Rol.ADMIN || motivo.isBlank()) return
        decidir(approvalId, SolicitudHoraExtra.RECHAZADA, motivo.trim(), "Solicitud rechazada.")
    }

    private fun decidir(
        approvalId: String,
        estado: String,
        nota: String?,
        mensaje: String
    ) {
        // aprobar y rechazar se guardan en Room y quedan pendientes de envío.
        // Si la misma solicitud ya se está decidiendo, se ignora el segundo toque.
        if (!decisionesEnCurso.add(approvalId)) return
        viewModelScope.launch {
            try {
                repositorio.decidirSolicitud(
                    approvalId = approvalId,
                    estado = estado,
                    approverId = usuario?.id.orEmpty(),
                    nota = nota
                )
                _uiState.update { it.copy(mensaje = mensaje, error = null) }
                cargar()
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        mensaje = "No se pudo actualizar la solicitud.",
                        error = error.message
                    )
                }
            } finally {
                decisionesEnCurso.remove(approvalId)
            }
        }
    }

    // Limpia el mensaje para no repetirlo
    fun limpiarMensaje() {
        _uiState.update { it.copy(mensaje = null) }
    }
}
