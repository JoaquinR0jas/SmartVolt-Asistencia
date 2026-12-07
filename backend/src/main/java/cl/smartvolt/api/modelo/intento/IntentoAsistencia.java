package cl.smartvolt.api.modelo.intento;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Intento de asistencia que la app no pudo concretar.
 *
 * Guarda el motivo del bloqueo (geocerca, GPS, baliza, permisos, duplicado o
 * error de guardado) y los datos de ubicacion disponibles en ese momento.
 * No contiene claves ni datos de autenticacion.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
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
