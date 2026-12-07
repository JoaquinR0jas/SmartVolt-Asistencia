package cl.smartvolt.asistencia.viewmodel.obrero

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cl.smartvolt.asistencia.datos.Contenedor
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.IntentoAsistencia
import cl.smartvolt.asistencia.util.Baliza
import cl.smartvolt.asistencia.util.EstadoBaliza
import cl.smartvolt.asistencia.util.EstadoPermiso
import cl.smartvolt.asistencia.util.EstadoUbicacion
import cl.smartvolt.asistencia.util.Fechas
import cl.smartvolt.asistencia.util.Geocerca
import cl.smartvolt.asistencia.util.Jornada
import cl.smartvolt.asistencia.util.Notificacion
import cl.smartvolt.asistencia.util.ResultadoBaliza
import cl.smartvolt.asistencia.util.ResultadoUbicacion
import cl.smartvolt.asistencia.datos.sesion.Sesion
import cl.smartvolt.asistencia.util.Ubicacion
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// todo lo que la pantalla necesita saber para dejar marcar
data class AsistenciaUiState(
    val permiso: EstadoPermiso = EstadoPermiso.NO_SOLICITADO,
    val ubicacion: ResultadoUbicacion? = null,
    val baliza: ResultadoBaliza? = null,
    val faena: Faena? = null,
    val distanciaMetros: Double? = null,
    val verificando: Boolean = false,
    val guardando: Boolean = false,
    val mensaje: String? = null,
    val pendientes: Int = 0,
    val intentosFallidos: Int = 0,
    val jornada: Jornada = Jornada(),
    val ultimaMarca: Asistencia? = null,
    val cargando: Boolean = true,
    val deCache: Boolean = false,
    val error: String? = null
) {
    val dentroDeFaena: Boolean
        get() {
            val actual = faena ?: return false
            val distancia = distanciaMetros ?: return true
            return distancia <= actual.radiusMeters
        }

    val puedeRegistrar: Boolean
        get() = faena != null &&
            ubicacion?.estado == EstadoUbicacion.LISTA &&
            baliza?.estado == EstadoBaliza.ENCONTRADA &&
            dentroDeFaena

    // Se puede entrar mientras no haya una entrada abierta. Después de una
    // salida se permite un segundo par entrada/salida el mismo día.
    val puedeEntrar: Boolean get() = puedeRegistrar && !jornada.entradaAbierta
    val puedeSalir: Boolean get() = puedeRegistrar && jornada.entradaAbierta

    val mensajeUbicacion: String
        get() {
            val resultado = ubicacion ?: return "Aún no se ha verificado la ubicación."
            return when (resultado.estado) {
                EstadoUbicacion.LISTA -> {
                    val precision = resultado.accuracyMeters
                    val base = if (precision != null) {
                        "Ubicación lista. Precisión estimada: ${precision.roundToInt()} m."
                    } else {
                        "Ubicación lista."
                    }
                    val actual = faena
                    val distancia = distanciaMetros
                    when {
                        actual == null -> "$base La faena no está configurada."
                        distancia == null -> "$base Sin referencia de la faena."
                        distancia <= actual.radiusMeters ->
                            "$base Estás dentro de ${actual.name} (${distancia.roundToInt()} m del centro)."
                        else ->
                            "$base Estás fuera de ${actual.name} (${distancia.roundToInt()} m del centro, " +
                                "radio ${actual.radiusMeters} m)."
                    }
                }
                EstadoUbicacion.SIN_PERMISO -> "Falta el permiso de ubicación."
                EstadoUbicacion.UBICACION_APAGADA -> "La ubicación del teléfono está apagada."
                EstadoUbicacion.TIEMPO_AGOTADO -> "No se obtuvo una lectura de GPS a tiempo."
                EstadoUbicacion.NO_DISPONIBLE -> "La ubicación no está disponible en este equipo."
                EstadoUbicacion.ERROR -> "Ocurrió un error al leer la ubicación."
            }
        }

    val mensajeBaliza: String
        get() {
            val resultado = baliza ?: return "Aún no se ha escaneado la baliza."
            return when (resultado.estado) {
                EstadoBaliza.ENCONTRADA -> "Baliza detectada con señal ${resultado.rssi ?: 0} dBm."
                EstadoBaliza.NO_ENCONTRADA -> "No se detectó la baliza. Acércate e intenta de nuevo."
                EstadoBaliza.SIN_PERMISO -> "Falta el permiso de Bluetooth para escanear."
                EstadoBaliza.BLUETOOTH_APAGADO -> "El Bluetooth está apagado."
                EstadoBaliza.NO_SOPORTADA -> "Este teléfono no soporta Bluetooth de baja energía."
                EstadoBaliza.TIEMPO_AGOTADO -> "El escaneo de la baliza no terminó a tiempo."
                EstadoBaliza.ERROR -> "Ocurrió un error al escanear la baliza."
            }
        }
}

// Controla permisos, ubicacion, baliza y registro de marcas
class AsistenciaViewModel(
    application: Application,
    private val repositorio: Repositorio,
    private val ubicacion: Ubicacion = Ubicacion(application),
    private val baliza: Baliza = Baliza(application),
    private val notificacion: Notificacion = Notificacion(application)
) : AndroidViewModel(application) {

    // Constructor que usa viewModel() en Compose.
    constructor(application: Application) : this(application, Contenedor.repositorio)

    // Sin sesión no se inventa un trabajador de demostración: una marca sin
    // dueño se atribuiría a otra cuenta. La pantalla queda bloqueada.
    private val workerId = Sesion.usuario?.id.orEmpty()
    private val siteId = Sesion.usuario?.faenaId.orEmpty()

    // Evita dos marcas por un doble toque antes de que Compose alcance a
    // deshabilitar el botón.
    private var registrando = false
    // Evita guardar dos veces el mismo intento fallido por toques repetidos.
    private var ultimaFirmaIntento: String? = null
    private var ultimoIntentoMillis = 0L

    private val _uiState = MutableStateFlow(AsistenciaUiState())
    val uiState: StateFlow<AsistenciaUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    // Carga la faena y las marcas del trabajador. También se usa como acción de
    // reintento cuando falla la red.
    fun cargar() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val faena = repositorio.obtenerFaena(siteId)
                val marcas = repositorio.listarAsistencias(siteId = null, workerId = workerId)
                val intentos = repositorio.listarIntentos(siteId = null, workerId = workerId)
                _uiState.update {
                    it.copy(
                        cargando = false,
                        faena = faena,
                        // La tarjeta de sincronización cuenta marcas e intentos
                        // pendientes; antes solo miraba las marcas.
                        pendientes = marcas.count { marca ->
                            marca.syncState == Asistencia.PENDING_SYNC
                        } + intentos.count { intento ->
                            intento.syncState == IntentoAsistencia.PENDING_SYNC
                        },
                        intentosFallidos = intentos.size,
                        jornada = Fechas.estadoJornada(marcas),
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
                        error = error.message ?: "No se pudieron leer las marcas locales."
                    )
                }
            }
        }
    }

    // Guarda si el usuario concedió, negó o bloqueó el permiso de ubicación.
    // Bloqueado es distinto de negado: solo en ese caso abrimos los ajustes.
    fun actualizarPermiso(concedido: Boolean, bloqueado: Boolean) {
        _uiState.update {
            it.copy(
                permiso = when {
                    concedido -> EstadoPermiso.CONCEDIDO
                    bloqueado -> EstadoPermiso.BLOQUEADO
                    else -> EstadoPermiso.DENEGADO
                }
            )
        }
    }

    // Pide ubicacion y baliza al mismo tiempo y calcula la distancia
    fun verificar() {
        if (_uiState.value.verificando) return

        // ubicación y baliza se piden en paralelo para no demorar el doble
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    verificando = true,
                    mensaje = null,
                    ubicacion = null,
                    baliza = null,
                    distanciaMetros = null
                )
            }

            try {
                val lecturaPendiente = async { ubicacion.obtener() }
                val escaneoPendiente = async { baliza.escanear() }
                val lectura = lecturaPendiente.await()
                val escaneo = escaneoPendiente.await()
                val faena = repositorio.obtenerFaena(siteId)
                val distancia = if (faena != null &&
                    lectura.estado == EstadoUbicacion.LISTA &&
                    lectura.latitude != null && lectura.longitude != null
                ) {
                    Geocerca.distanciaMetros(
                        lectura.latitude,
                        lectura.longitude,
                        faena.latitude,
                        faena.longitude
                    )
                } else {
                    null
                }

                _uiState.update {
                    it.copy(
                        ubicacion = lectura,
                        baliza = escaneo,
                        faena = faena,
                        distanciaMetros = distancia,
                        permiso = when (lectura.estado) {
                            EstadoUbicacion.LISTA -> EstadoPermiso.CONCEDIDO
                            EstadoUbicacion.SIN_PERMISO -> EstadoPermiso.DENEGADO
                            else -> it.permiso
                        }
                    )
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        mensaje = "No se pudo verificar la presencia. Intenta de nuevo.",
                        error = error.message
                    )
                }
            } finally {
                _uiState.update { it.copy(verificando = false) }
            }
        }
    }

    // Registra una entrada nueva. Solo se bloquea si la entrada anterior sigue
    // abierta (sin salida); si ya hubo un par completo, se permite otro.
    fun registrarEntrada() = registrar(Asistencia.TYPE_CHECK_IN)

    // Registra la salida de la entrada que está abierta.
    fun registrarSalida() = registrar(Asistencia.TYPE_CHECK_OUT)

    // Revisa la jornada y guarda la marca localmente. Si el intento se bloquea
    // por geocerca, GPS, baliza, permisos, duplicado o error de guardado, deja
    // un registro de intento fallido en Room para sincronizarlo después.
    private fun registrar(tipo: String) {
        val estado = _uiState.value
        if (estado.guardando || registrando) return
        if (workerId.isBlank() || siteId.isBlank()) {
            _uiState.update {
                it.copy(
                    mensaje = null,
                    error = "No hay una sesión activa. Vuelve a iniciar sesión."
                )
            }
            return
        }

        // ojo, la entrada y la salida se guardan como marcas separadas.
        // Con dos pares, entradaAbierta es la que manda y no "tieneEntrada".
        if (tipo == Asistencia.TYPE_CHECK_IN && estado.jornada.entradaAbierta) {
            val motivo = "Ya tienes una entrada abierta. Registra la salida primero."
            registrando = true
            registrarIntentoFallido(tipo, motivo, estado) { registrando = false }
            _uiState.update { it.copy(mensaje = motivo) }
            return
        }
        if (tipo == Asistencia.TYPE_CHECK_OUT && !estado.jornada.entradaAbierta) {
            val motivo = "No hay una entrada abierta para registrar la salida."
            registrando = true
            registrarIntentoFallido(tipo, motivo, estado) { registrando = false }
            _uiState.update { it.copy(mensaje = motivo) }
            return
        }
        if (!estado.puedeRegistrar) {
            val motivo = motivoParaNoRegistrar(estado)
            registrando = true
            registrarIntentoFallido(tipo, motivo, estado) { registrando = false }
            _uiState.update { it.copy(mensaje = motivo) }
            return
        }

        val lectura = estado.ubicacion ?: return
        val escaneo = estado.baliza ?: return

        registrando = true
        _uiState.update { it.copy(guardando = true, mensaje = null) }

        viewModelScope.launch {
            try {
                val marca = Asistencia(
                    id = UUID.randomUUID().toString(),
                    workerId = workerId,
                    siteId = siteId,
                    timestampMillis = lectura.capturadaMillis ?: System.currentTimeMillis(),
                    type = tipo,
                    latitude = lectura.latitude,
                    longitude = lectura.longitude,
                    accuracyMeters = lectura.accuracyMeters,
                    beaconId = escaneo.beaconId,
                    rssi = escaneo.rssi,
                    mockSignal = lectura.simulada,
                    // Room es la fuente principal: la marca nace pendiente de envío.
                    syncState = Asistencia.PENDING_SYNC
                )
                repositorio.guardarAsistencia(marca)

                if (tipo == Asistencia.TYPE_CHECK_IN) {
                    notificacion.avisarEntrada()
                } else {
                    notificacion.avisarSalida()
                }

                val nombre = if (tipo == Asistencia.TYPE_CHECK_IN) "Entrada" else "Salida"
                _uiState.update {
                    it.copy(
                        ultimaMarca = marca,
                        error = null,
                        mensaje = "$nombre registrada a las ${Fechas.hora(marca.timestampMillis)}. " +
                            "Marca guardada. Pendiente de sincronizar."
                    )
                }
                // Refresca la jornada y las marcas con lo que quedó en Room.
                cargar()
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (error: Exception) {
                // El error va en la tarjeta roja; la marca no se pierde de Room.
                // El intento fallido sí queda guardado para revisión posterior.
                val detalle = error.message ?: "error desconocido"
                registrarIntentoFallido(
                    tipo,
                    "No se pudo guardar la marca en el teléfono: $detalle",
                    estado
                )
                _uiState.update {
                    it.copy(
                        mensaje = null,
                        error = error.message ?: "No se pudo guardar la marca en el teléfono."
                    )
                }
            } finally {
                registrando = false
                _uiState.update { it.copy(guardando = false) }
            }
        }
    }

    // Guarda un intento fallido con los datos disponibles. Nunca lanza: si el
    // guardado falla, la pantalla muestra el motivo original de todas formas.
    private fun registrarIntentoFallido(
        tipo: String,
        motivo: String,
        estado: AsistenciaUiState,
        alTerminar: () -> Unit = {}
    ) {
        val ahora = System.currentTimeMillis()
        val firma = "$tipo|$motivo"
        if (firma == ultimaFirmaIntento && ahora - ultimoIntentoMillis < 5_000L) {
            // El mismo motivo ya quedó registrado hace instantes: no se
            // duplica la evidencia por un segundo toque.
            alTerminar()
            return
        }
        ultimaFirmaIntento = firma
        ultimoIntentoMillis = ahora
        val intento = IntentoAsistencia(
            id = UUID.randomUUID().toString(),
            workerId = workerId,
            siteId = siteId,
            timestampMillis = estado.ubicacion?.capturadaMillis ?: System.currentTimeMillis(),
            type = tipo,
            reason = motivo,
            latitude = estado.ubicacion?.latitude,
            longitude = estado.ubicacion?.longitude,
            accuracyMeters = estado.ubicacion?.accuracyMeters,
            beaconId = estado.baliza?.beaconId,
            syncState = IntentoAsistencia.PENDING_SYNC
        )
        viewModelScope.launch {
            try {
                repositorio.guardarIntento(intento)
                _uiState.update { actual ->
                    actual.copy(
                        intentosFallidos = actual.intentosFallidos + 1,
                        pendientes = actual.pendientes + 1,
                        mensaje = "$motivo Intento registrado."
                    )
                }
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (_: Exception) {
                // El motivo original se mantiene en pantalla y el intento no
                // se contabiliza si Room no pudo guardarlo.
                _uiState.update { actual ->
                    actual.copy(mensaje = "$motivo No se pudo guardar el intento.")
                }
            } finally {
                alTerminar()
            }
        }
    }

    // Explica por que todavia no se puede marcar
    private fun motivoParaNoRegistrar(estado: AsistenciaUiState): String {
        val faena = estado.faena
            ?: return "Faena no configurada. Pide al administrador que configure la faena."
        val ubicacion = estado.ubicacion
        if (ubicacion == null) {
            return if (estado.permiso == EstadoPermiso.DENEGADO ||
                estado.permiso == EstadoPermiso.BLOQUEADO
            ) {
                "Falta el permiso de ubicación."
            } else {
                "Primero verifica la presencia: se necesita una lectura de ubicación."
            }
        }
        if (ubicacion.estado != EstadoUbicacion.LISTA) {
            return estado.mensajeUbicacion
        }
        val baliza = estado.baliza
        if (baliza == null) {
            return "Primero verifica la presencia: se necesita detectar la baliza."
        }
        if (baliza.estado != EstadoBaliza.ENCONTRADA) {
            return estado.mensajeBaliza
        }
        val distancia = estado.distanciaMetros
        if (distancia != null && distancia > faena.radiusMeters) {
            return "No puedes registrar: estás a ${distancia.roundToInt()} m del centro de " +
                "${faena.name}. El radio permitido es de ${faena.radiusMeters} m."
        }
        return "No se puede registrar la marca en este momento."
    }

    // Esconde el mensaje de la pantalla
    fun descartarMensaje() {
        _uiState.update { it.copy(mensaje = null) }
    }
}
