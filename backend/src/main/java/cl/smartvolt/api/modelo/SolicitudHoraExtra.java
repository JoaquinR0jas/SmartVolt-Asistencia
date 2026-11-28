package cl.smartvolt.api.modelo;

/**
 * Solicitud de horas extra creada por un trabajador y revisada por un administrador.
 */
public record SolicitudHoraExtra(
        String approvalId,
        String workerId,
        String siteId,
        long dateMillis,
        long authorizedStartMillis,
        long authorizedEndMillis,
        String approverRole,
        String approverId,
        String status,
        String reason,
        String decisionNote,
        long createdAtMillis
) {
}
