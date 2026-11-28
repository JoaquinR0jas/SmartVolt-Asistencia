package cl.smartvolt.asistencia.modelo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// cada solicitud queda con su estado hasta que el admin la revise
// data class simple: la persistencia ahora vive en el microservicio REST
data class SolicitudHoraExtra(
    val approvalId: String,
    val workerId: String,
    val siteId: String,
    val dateMillis: Long,
    val authorizedStartMillis: Long,
    val authorizedEndMillis: Long,
    val approverRole: String,
    val approverId: String,
    val status: String = PENDIENTE,
    val reason: String? = null,
    val decisionNote: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val fecha: LocalDate
        get() = Instant.ofEpochMilli(dateMillis).atZone(ZoneOffset.UTC).toLocalDate()

    val estado: EstadoSolicitud
        get() = EstadoSolicitud.entries.firstOrNull { it.name == status }
            ?: EstadoSolicitud.PENDIENTE

    companion object {
        const val PENDIENTE = "PENDIENTE"
        const val APROBADA = "APROBADA"
        const val RECHAZADA = "RECHAZADA"
        const val CANCELADA = "CANCELADA"
    }
}

enum class EstadoSolicitud(val etiqueta: String) {
    PENDIENTE("Pendiente"),
    APROBADA("Aprobada"),
    RECHAZADA("Rechazada"),
    CANCELADA("Cancelada")
}
