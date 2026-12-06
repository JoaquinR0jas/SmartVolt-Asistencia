package cl.smartvolt.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import cl.smartvolt.api.modelo.Faena;
import cl.smartvolt.api.repositorio.FaenaRepositorio;

/**
 * Crea las tablas al arrancar y siembra la faena por defecto.
 * El backend ya no maneja usuarios: no hay tabla ni cuentas iniciales.
 */
@Component
public class InicializadorBaseDatos implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorBaseDatos.class);

    private final JdbcTemplate jdbc;
    private final FaenaRepositorio faenas;
    private final String faenaPorDefecto;

    public InicializadorBaseDatos(
            JdbcTemplate jdbc,
            FaenaRepositorio faenas,
            @Value("${smartvolt.faena-default:FAENA-DEMO-01}") String faenaPorDefecto) {
        this.jdbc = jdbc;
        this.faenas = faenas;
        this.faenaPorDefecto = faenaPorDefecto;
    }

    /**
     * Punto de entrada al arrancar Spring: crea las tablas y despues la faena
     * por defecto.
     */
    @Override
    public void run(ApplicationArguments args) {
        crearTablas();
        sembrarFaenaPorDefecto();
    }

    /**
     * Crea las tablas si no existen y agrega los indices de los filtros que usa
     * la app. Todo con IF NOT EXISTS para poder arrancar varias veces.
     */
    private void crearTablas() {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS faenas (
                  siteId TEXT PRIMARY KEY,
                  name TEXT NOT NULL,
                  address TEXT NOT NULL,
                  latitude REAL NOT NULL,
                  longitude REAL NOT NULL,
                  radiusMeters INTEGER NOT NULL,
                  perimeterVersion INTEGER NOT NULL,
                  active INTEGER NOT NULL
                )
                """);

        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS asistencias (
                  id TEXT PRIMARY KEY,
                  workerId TEXT NOT NULL,
                  siteId TEXT NOT NULL,
                  timestampMillis INTEGER NOT NULL,
                  type TEXT NOT NULL,
                  latitude REAL,
                  longitude REAL,
                  accuracyMeters REAL,
                  beaconId TEXT,
                  rssi INTEGER,
                  mockSignal INTEGER NOT NULL,
                  syncState TEXT NOT NULL
                )
                """);

        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS solicitudes_horas_extra (
                  approvalId TEXT PRIMARY KEY,
                  workerId TEXT NOT NULL,
                  siteId TEXT NOT NULL,
                  dateMillis INTEGER NOT NULL,
                  authorizedStartMillis INTEGER NOT NULL,
                  authorizedEndMillis INTEGER NOT NULL,
                  approverRole TEXT NOT NULL,
                  approverId TEXT NOT NULL,
                  status TEXT NOT NULL,
                  reason TEXT,
                  decisionNote TEXT,
                  createdAtMillis INTEGER NOT NULL
                )
                """);

        // Indices para los filtros y el orden que usan asistencias y solicitudes.
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_workerId ON asistencias(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_siteId ON asistencias(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_timestampMillis ON asistencias(timestampMillis)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_workerId ON solicitudes_horas_extra(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_siteId ON solicitudes_horas_extra(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_createdAtMillis ON solicitudes_horas_extra(createdAtMillis)");
    }

    /**
     * Si no existe la faena configurada, la crea con datos de ejemplo.
     */
    private void sembrarFaenaPorDefecto() {
        if (faenas.buscar(faenaPorDefecto).isPresent()) {
            return;
        }
        faenas.guardar(new Faena(
                faenaPorDefecto,
                "Faena Andes",
                "Camino a Farellones km 12, Lo Barnechea",
                -33.35,
                -70.52,
                300,
                1,
                true
        ));
        log.info("Faena por defecto {} creada", faenaPorDefecto);
    }
}
