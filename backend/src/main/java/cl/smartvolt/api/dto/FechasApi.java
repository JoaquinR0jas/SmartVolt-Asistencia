package cl.smartvolt.api.dto;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Fechas legibles para las vistas de navegador.
 *
 * Los millis siguen disponibles en el JSON. Ademas se agrega una fecha con
 * hora de Chile para que /api/asistencias y /api/solicitudes se entiendan sin
 * convertir el epoch a mano.
 */
public final class FechasApi {

    private static final ZoneId ZONA_CHILE = ZoneId.of("America/Santiago");
    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT);

    private FechasApi() {
    }

    public static String legible(long millis) {
        if (millis <= 0) {
            return "";
        }
        return FORMATO.format(Instant.ofEpochMilli(millis).atZone(ZONA_CHILE));
    }
}
