package cl.smartvolt.api.modelo.asistencia;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Marca de entrada o salida registrada por la app.
 * Los datos de GPS y baliza son opcionales porque el telefono puede no tenerlos.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Asistencia(
        String id,
        String workerId,
        String siteId,
        long timestampMillis,
        String type,
        Double latitude,
        Double longitude,
        Double accuracyMeters,
        String beaconId,
        Integer rssi,
        boolean mockSignal,
        String syncState
) {
}
