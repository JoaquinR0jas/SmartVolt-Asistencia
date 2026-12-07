package cl.smartvolt.api.dto.asistencia;

/**
 * Marca de asistencia enriquecida para la vista JSON del navegador.
 * Agrega el nombre del trabajador y la fecha legible sin exponer datos
 * sensibles: las marcas no contienen claves.
 */
public record AsistenciaVista(
        String id,
        String workerId,
        String workerNombre,
        String siteId,
        long timestampMillis,
        String fecha,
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
