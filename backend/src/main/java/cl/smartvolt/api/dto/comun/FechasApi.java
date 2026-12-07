package cl.smartvolt.api.dto.comun;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Fechas legibles para las vistas de navegador.
 *
 * Los millis siguen disponibles en el JSON. Ademas se agrega una fecha con
 * hora de Chile para que /api/asistencias y /api/solicitudes se entiendan sin
 * convertir el epoch a mano.
 *
 * dateMillis representa un dia calendario guardado como medianoche UTC. Por
 * eso las fechas de calendario se formatean en UTC; usar Chile mostraria el
 * dia anterior durante la noche.
 */
public final class FechasApi {

    private static final ZoneId ZONA_CHILE = ZoneId.of("America/Santiago");
    private static final DateTimeFormatter FORMATO_FECHA_HORA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT);
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT);

    private FechasApi() {
    }

    public static String legible(long millis) {
        if (millis <= 0) {
            return "";
        }
        try {
            return FORMATO_FECHA_HORA.format(Instant.ofEpochMilli(millis).atZone(ZONA_CHILE));
        } catch (DateTimeException | ArithmeticException error) {
            return "";
        }
    }

    /**
     * Formatea un dia calendario (medianoche UTC) sin desplazarlo a otra zona.
     */
    public static String fechaCalendario(long millis) {
        if (millis <= 0) {
            return "";
        }
        try {
            return FORMATO_FECHA.format(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC));
        } catch (DateTimeException | ArithmeticException error) {
            return "";
        }
    }
}
