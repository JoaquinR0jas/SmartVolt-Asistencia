package cl.smartvolt.api.modelo;

/**
 * Intento de asistencia que la app no pudo concretar.
 *
 * Guarda el motivo del bloqueo (geocerca, GPS, baliza, permisos, duplicado o
 * error de guardado) y los datos de ubicacion disponibles en ese momento.
 * No contiene claves ni datos de autenticacion.
 */
public record IntentoAsistencia(
        String id,
        String workerId,
        String siteId,
        long timestampMillis,
        String type,
        String reason,
        Double latitude,
        Double longitude,
        Double accuracyMeters,
        String beaconId,
        String syncState
) {
}
