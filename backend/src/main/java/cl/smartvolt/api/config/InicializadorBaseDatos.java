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
import cl.smartvolt.api.servicio.DemoServicio;

/**
 * Crea las tablas al arrancar, siembra la faena por defecto y, si SEED_DEMO=true,
 * carga las marcas y solicitudes de ejemplo.
 */
@Component
public class InicializadorBaseDatos implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorBaseDatos.class);
    private static final String SITE_DEMO = "FAENA-DEMO-01";

    private final JdbcTemplate jdbc;
    private final FaenaRepositorio faenas;
    private final DemoServicio demo;
    private final boolean sembrarDemo;

    public InicializadorBaseDatos(JdbcTemplate jdbc,
                                  FaenaRepositorio faenas,
                                  DemoServicio demo,
                                  @Value("${smartvolt.seed-demo:false}") boolean sembrarDemo) {
        this.jdbc = jdbc;
        this.faenas = faenas;
        this.demo = demo;
        this.sembrarDemo = sembrarDemo;
    }

    @Override
    public void run(ApplicationArguments args) {
        crearTablas();
        sembrarFaenaPorDefecto();
        if (sembrarDemo) {
            var resultado = demo.sembrar();
            log.info("Datos demo cargados: {} asistencias, {} solicitudes",
                    resultado.asistencias(), resultado.solicitudes());
        }
    }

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
    }

    private void sembrarFaenaPorDefecto() {
        if (faenas.buscar(SITE_DEMO).isPresent()) {
            return;
        }
        faenas.guardar(new Faena(
                SITE_DEMO,
                "Faena Andes",
                "Camino a Farellones km 12, Lo Barnechea",
                -33.35,
                -70.52,
                300,
                1,
                true
        ));
        log.info("Faena por defecto {} creada", SITE_DEMO);
    }
}
