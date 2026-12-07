package cl.smartvolt.api.modelo.faena;

/**
 * Faena (sitio de trabajo) con su geocerca.
 * Se usa tanto para leer como para guardar; el siteId siempre viene en la ruta.
 */
public record Faena(
        String siteId,
        String name,
        String address,
        double latitude,
        double longitude,
        int radiusMeters,
        int perimeterVersion,
        boolean active
) {
}
