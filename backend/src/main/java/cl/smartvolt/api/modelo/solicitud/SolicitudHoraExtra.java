package cl.smartvolt.api.modelo.solicitud;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Solicitud de horas extra creada por un trabajador y revisada por un administrador.
 *
 * La app envia ademas su propio syncState local; el backend no lo necesita
 * porque la sincronizacion ya es la confirmacion, asi que se ignora.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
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
