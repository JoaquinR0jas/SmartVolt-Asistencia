package cl.smartvolt.api.dto.solicitud;

/**
 * Solicitud de horas extra enriquecida para la vista JSON del navegador.
 * Incluye el nombre del trabajador y fechas legibles, ademas de los millis
 * originales. No contiene claves ni datos de autenticacion.
 */
public record SolicitudVista(
        String approvalId,
        String workerId,
        String workerNombre,
        String siteId,
        long dateMillis,
        String fecha,
        long authorizedStartMillis,
        String fechaInicio,
        long authorizedEndMillis,
        String fechaFin,
        String approverRole,
        String approverId,
        String approverNombre,
        String status,
        String reason,
        String decisionNote,
        long createdAtMillis,
        String fechaCreacion
) {
}
