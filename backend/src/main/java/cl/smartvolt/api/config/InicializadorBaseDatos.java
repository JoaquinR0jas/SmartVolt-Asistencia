package cl.smartvolt.api.config;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import cl.smartvolt.api.modelo.faena.Faena;
import cl.smartvolt.api.modelo.usuario.Usuario;
import cl.smartvolt.api.repositorio.faena.FaenaRepositorio;
import cl.smartvolt.api.repositorio.usuario.UsuarioRepositorio;

/**
 * Crea las tablas al arrancar, migra una tabla usuarios antigua, siembra la
 * faena por defecto y deja tres perfiles seguros de demostracion visibles en
 * /api/usuarios.
 *
 * El backend no recibe ni guarda claves: la tabla usuarios solo tiene campos
 * publicos del perfil y la app sigue siendo la fuente de verdad.
 */
@Component
public class InicializadorBaseDatos implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorBaseDatos.class);
    private static final Set<String> COLUMNAS_SENSIBLES =
            Set.of("clavehash", "clave", "clave_hash", "pin", "password", "contrasena");
    private static final Set<String> COLUMNAS_USUARIOS = Set.of(
            "id", "nombre", "correo", "rol", "faenaid", "capatazid", "activo", "creadomillis");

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
     * usuarios antigua (sin dejar hashes), crea los indices, siembra los
     * perfiles demo y despues la faena por defecto.
     */
    @Override
    public void run(ApplicationArguments args) {
        crearTablas();
        migrarUsuariosAntiguos();
        crearIndicesUsuarios();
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

        // Indices de las tablas que no se migran. Los de usuarios se crean
        // despues de la migracion, porque una tabla antigua podria no tener
        // todas las columnas nuevas.
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_workerId ON asistencias(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_siteId ON asistencias(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_asistencias_timestampMillis ON asistencias(timestampMillis)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_intentos_workerId ON intentos_asistencia(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_intentos_siteId ON intentos_asistencia(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_intentos_timestampMillis ON intentos_asistencia(timestampMillis)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_workerId ON solicitudes_horas_extra(workerId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_siteId ON solicitudes_horas_extra(siteId)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_solicitudes_createdAtMillis ON solicitudes_horas_extra(createdAtMillis)");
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
     *
     * Se leen las columnas reales con PRAGMA para tolerar versiones antiguas
     * que no tenian capatazId o creadoMillis.
     */
    private void migrarUsuariosAntiguos() {
        List<String> columnas = columnasDe("usuarios");
        boolean tieneColumnasSensibles = columnas.stream().anyMatch(COLUMNAS_SENSIBLES::contains);
        boolean esquemaCompleto = columnas.containsAll(COLUMNAS_USUARIOS);
        if (esquemaCompleto && !tieneColumnasSensibles) {
            return;
        }
        if (!columnas.contains("id")) {
            throw new IllegalStateException(
                    "La tabla usuarios antigua no tiene columna id; no se puede migrar");
        }

        String nombre = expresion(columnas, "nombre", "''");
        String correo = expresion(columnas, "correo", "''");
        String rol = expresion(columnas, "rol", "'OBRERO'");
        String faena = expresion(columnas, "faenaid", "?");
        String capataz = expresion(columnas, "capatazid", "NULL");
        String activo = expresion(columnas, "activo", "1");
        String creado = expresion(columnas, "creadomillis",
                "CAST(strftime('%s','now') AS INTEGER) * 1000");

        transacciones.executeWithoutResult(estado -> {
            jdbc.execute("DROP TABLE IF EXISTS usuarios_legacy");
            jdbc.execute("ALTER TABLE usuarios RENAME TO usuarios_legacy");
            crearTablaUsuarios();
            jdbc.update("""
                    INSERT OR IGNORE INTO usuarios
                        (id, nombre, correo, rol, faenaId, capatazId, activo, creadoMillis)
                    SELECT id, %s, %s, %s, %s, %s, %s, %s
                    FROM usuarios_legacy
                    """.formatted(nombre, correo, rol, faena, capataz, activo, creado),
                    faenaPorDefecto);
            jdbc.execute("DROP TABLE usuarios_legacy");
        });
        log.info("Tabla usuarios antigua migrada sin conservar claves ni hashes");
    }

    /**
     * Indices de usuarios, despues de asegurar que la tabla tiene las columnas
     * nuevas.
     */
    private void crearIndicesUsuarios() {
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_usuarios_rol ON usuarios(rol)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_usuarios_faena ON usuarios(faenaId)");
    }

    private List<String> columnasDe(String tabla) {
        return jdbc.query(
                "PRAGMA table_info(" + tabla + ")",
                (rs, numero) -> rs.getString("name").toLowerCase(Locale.ROOT));
    }

    private String expresion(List<String> columnas, String columna, String respaldo) {
        if (!columnas.contains(columna)) {
            return respaldo;
        }
        if ("NULL".equals(respaldo)) {
            return columna;
        }
        return "COALESCE(" + columna + ", " + respaldo + ")";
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
