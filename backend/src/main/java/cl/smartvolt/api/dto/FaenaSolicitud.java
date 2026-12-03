package cl.smartvolt.api.dto;

/**
 * Cuerpo de PUT /api/faenas/{siteId}. Usa envoltorios para distinguir un campo
 * faltante de un valor 0 o false.
 */
public record FaenaSolicitud(
        String siteId,
        String name,
        String address,
        Double latitude,
        Double longitude,
        Integer radiusMeters,
        Integer perimeterVersion,
        Boolean active
) {
}
