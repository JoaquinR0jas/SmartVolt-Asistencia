package cl.smartvolt.api.modelo;

/**
 * Cuerpo de PATCH /api/solicitudes/{approvalId}.
 * Solo se actualizan estos campos; el resto de la solicitud se conserva.
 */
public record DecisionSolicitud(
        String status,
        String approverId,
        String decisionNote,
        String approverRole
) {
}
