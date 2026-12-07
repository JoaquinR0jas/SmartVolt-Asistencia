package cl.smartvolt.api.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import cl.smartvolt.api.modelo.Faena;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.repositorio.FaenaRepositorio;
import cl.smartvolt.api.repositorio.UsuarioRepositorio;

/**
 * Crea las tablas al arrancar, siembra la faena por defecto y deja tres
 * perfiles seguros de demostracion visibles en /api/usuarios.
 *
 * El backend no recibe ni guarda claves: la tabla usuarios solo tiene campos
 * publicos del perfil y la app sigue siendo la fuente de verdad.
 */
@Component
public class InicializadorBaseDatos implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorBaseDatos.class);

    private final JdbcTemplate jdbc;
    private final FaenaRepositorio faenas;
    private final UsuarioRepositorio usuarios;
    private final TransactionTemplate transacciones;
    private final String faenaPorDefecto;

    public InicializadorBaseDatos(
            JdbcTemplate jdbc,
            FaenaRepositorio faenas,
            UsuarioRepositorio usuarios,
            PlatformTransactionManager gestorTransacciones,
            @Value("${smartvolt.faena-default:FAENA-DEMO-01}") String faenaPorDefecto) {
        this.jdbc = jdbc;
        this.faenas = faenas;
        this.usuarios = usuarios;
        this.transacciones = new TransactionTemplate(gestorTransacciones);
        this.faenaPorDefecto = faenaPorDefecto;
    }

    /**
     * Punto de entrada al arrancar Spring: crea las tablas, migra una tabla
     * usuarios antigua (sin dejar hashes), siembra los perfiles demo y
     * despues la faena por defecto.
     */
    @Override
    public void run(ApplicationArguments args) {
        crearTablas();
        migrarUsuariosAntiguos();
        sembrarUsuariosDemo();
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
                CREATE TABLE IF NOT EXISTS intentos_asistencia (
                  id TEXT PRIMARY KEY,
                  workerId TEXT NOT NULL,
                  siteId TEXT NOT NULL,
                  timestampMillis INTEGER NOT NULL,
                  type TEXT NOT NULL,
                  reason TEXT NOT NULL,
                  latitude REAL,
                  longitude REAL,
                  accuracyMeters REAL,
                  beaconId TEXT,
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

        // Perfiles saneados que la app comparte. No hay columnas para clave,
        // PIN ni hash: esos datos nunca salen del telefono.
        crearTablaUsuarios();

        // Indices para los filtros y el orden que usan asistencias y solicitudes.
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_workerId ON asistencias(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_siteId ON asistencias(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_timestampMillis ON asistencias(timestampMillis)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_intentos_workerId ON intentos_asistencia(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_intentos_siteId ON intentos_asistencia(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_intentos_timestampMillis ON intentos_asistencia(timestampMillis)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_workerId ON solicitudes_horas_extra(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_siteId ON solicitudes_horas_extra(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_createdAtMillis ON solicitudes_horas_extra(createdAtMillis)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_usuarios_rol ON usuarios(rol)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_usuarios_faena ON usuarios(faenaId)");
    }

    /**
     * Tabla usuarios segura. La usan tanto la creacion normal como la
     * migracion de una base antigua que todavia tenia claveHash.
     */
    private void crearTablaUsuarios() {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS usuarios (
                  id TEXT PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  correo TEXT NOT NULL,
                  rol TEXT NOT NULL,
                  faenaId TEXT NOT NULL,
                  capatazId TEXT,
                  activo INTEGER NOT NULL,
                  creadoMillis INTEGER NOT NULL
                )
                """);
    }

    /**
     * Una base local creada por una version anterior puede tener una tabla
     * usuarios con claveHash NOT NULL. Eso rompe el nuevo INSERT y ademas
     * dejaria hashes en el backend. La migracion copia solo los campos
     * visibles, elimina la tabla antigua y no conserva claves.
     */
    private void migrarUsuariosAntiguos() {
        List<String> columnas = jdbc.query(
                "PRAGMA table_info(usuarios)",
                (rs, numero) -> rs.getString("name"));
        if (!columnas.contains("claveHash") && !columnas.contains("clave")) {
            return;
        }

        transacciones.executeWithoutResult(estado -> {
            jdbc.execute("DROP TABLE IF EXISTS usuarios_legacy");
            jdbc.execute("ALTER TABLE usuarios RENAME TO usuarios_legacy");
            crearTablaUsuarios();
            jdbc.update("""
                    INSERT OR IGNORE INTO usuarios
                        (id, nombre, correo, rol, faenaId, capatazId, activo, creadoMillis)
                    SELECT id, nombre, correo, rol, faenaId, capatazId, activo, creadoMillis
                    FROM usuarios_legacy
                    """);
            jdbc.execute("DROP TABLE usuarios_legacy");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_usuarios_rol ON usuarios(rol)");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_usuarios_faena ON usuarios(faenaId)");
        });
        log.info("Tabla usuarios antigua migrada sin conservar claves ni hashes");
    }

    /**
     * Siembra los tres perfiles de demostracion sin claves para que
     * /api/usuarios no aparezca vacio antes de la primera sincronizacion.
     * INSERT OR IGNORE no sobrescribe cambios que ya haya enviado la app.
     */
    private void sembrarUsuariosDemo() {
        long ahora = System.currentTimeMillis();
        usuarios.sembrarSiNoExiste(new Usuario(
                "ADM-001",
                "Joaquin Rojas",
                "joaq.rojasl@duocuc.cl",
                "ADMIN",
                faenaPorDefecto,
                null,
                true,
                ahora
        ));
        usuarios.sembrarSiNoExiste(new Usuario(
                "CAP-001",
                "Julian Silva",
                "capataz@smartvolt.cl",
                "CAPATAZ",
                faenaPorDefecto,
                null,
                true,
                ahora
        ));
        usuarios.sembrarSiNoExiste(new Usuario(
                "OBR-001",
                "Valentina Vargas",
                "obrero@smartvolt.cl",
                "OBRERO",
                faenaPorDefecto,
                "CAP-001",
                true,
                ahora
        ));
        log.info("Perfiles demo disponibles en /api/usuarios (sin claves)");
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
