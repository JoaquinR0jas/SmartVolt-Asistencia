package cl.smartvolt.api.dto.faena;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Cuerpo de PUT /api/sync/faena. Usa envoltorios para distinguir un campo
 * faltante de un valor 0 o false.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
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
