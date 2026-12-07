package cl.smartvolt.api.dto.intento;

/**
 * Intento fallido enriquecido para la vista JSON del navegador.
 * Agrega el nombre del trabajador y la fecha legible en hora de Chile.
 */
public record IntentoVista(
        String id,
        String workerId,
        String workerNombre,
        String siteId,
        long timestampMillis,
        String fecha,
        String type,
        String reason,
        Double latitude,
        Double longitude,
        Double accuracyMeters,
        String beaconId,
        String syncState
) {
}
