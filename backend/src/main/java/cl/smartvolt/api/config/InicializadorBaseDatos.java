package cl.smartvolt.api.config;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import cl.smartvolt.api.modelo.Faena;
import cl.smartvolt.api.modelo.Rol;
import cl.smartvolt.api.modelo.UsuarioCuenta;
import cl.smartvolt.api.repositorio.FaenaRepositorio;
import cl.smartvolt.api.repositorio.UsuarioRepositorio;
import cl.smartvolt.api.servicio.AutenticacionServicio;

/**
 * Crea las tablas al arrancar, siembra la faena por defecto, el administrador
 * inicial y las cuentas demo de capataz y obrero. Ya no se cargan asistencias
 * ni solicitudes de ejemplo.
 */
@Component
public class InicializadorBaseDatos implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorBaseDatos.class);
    private static final String ADMIN_ID = "ADM-001";
    private static final String CAPATAZ_ID = "CAP-001";
    private static final String OBRERO_ID = "OBR-001";
    private static final String CAPATAZ_CORREO = "capataz@smartvolt.cl";
    private static final String OBRERO_CORREO = "obrero@smartvolt.cl";
    private static final String CLAVE_DEMO = "demo1234";

    private final JdbcTemplate jdbc;
    private final FaenaRepositorio faenas;
    private final UsuarioRepositorio usuarios;
    private final PasswordEncoder encoder;
    private final String faenaPorDefecto;
    private final String adminNombre;
    private final String adminCorreo;
    private final String adminClave;

    public InicializadorBaseDatos(
            JdbcTemplate jdbc,
            FaenaRepositorio faenas,
            UsuarioRepositorio usuarios,
            PasswordEncoder encoder,
            @Value("${smartvolt.faena-default:FAENA-DEMO-01}") String faenaPorDefecto,
            @Value("${admin.nombre:Joaquin Rojas}") String adminNombre,
            @Value("${admin.correo:joaq.rojasl@duocuc.cl}") String adminCorreo,
            @Value("${admin.clave:admin1234}") String adminClave) {
        this.jdbc = jdbc;
        this.faenas = faenas;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.faenaPorDefecto = faenaPorDefecto;
        this.adminNombre = adminNombre;
        this.adminCorreo = adminCorreo;
        this.adminClave = adminClave;
    }

    /**
     * Punto de entrada al arrancar Spring: primero crea las tablas, despues la
     * faena por defecto y al final el administrador inicial.
     */
    @Override
    public void run(ApplicationArguments args) {
        crearTablas();
        sembrarFaenaPorDefecto();
        sembrarAdmin();
        sembrarCuentasDemo();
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

        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS usuarios (
                  id TEXT PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  correo TEXT NOT NULL UNIQUE,
                  claveHash TEXT NOT NULL,
                  rol TEXT NOT NULL,
                  faenaId TEXT NOT NULL,
                  capatazId TEXT,
                  activo INTEGER NOT NULL,
                  creadoMillis INTEGER NOT NULL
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

    /**
     * Crea el administrador inicial solo si su correo no existe. Antes de
     * guardar revisa ADMIN_CLAVE: una clave vacia o de menos de 6 caracteres
     * dejaria la API sin un admin usable, asi que se corta el arranque.
     */
    private void sembrarAdmin() {
        if (adminClave == null || adminClave.isBlank() || adminClave.length() < 6) {
            throw new IllegalStateException(
                    "ADMIN_CLAVE debe tener al menos 6 caracteres y no puede estar vacia. "
                            + "Defina una clave valida antes de arrancar el backend.");
        }
        String correo = AutenticacionServicio.normalizarCorreo(adminCorreo);
        if (correo == null || correo.isBlank()) {
            log.warn("ADMIN_CORREO esta vacio; no se siembra el administrador");
            return;
        }
        if (usuarios.buscarPorCorreo(correo).isPresent()) {
            return;
        }
        if (usuarios.buscarPorId(ADMIN_ID).isPresent()) {
            log.warn("El id {} ya esta ocupado por otro correo; revisar usuarios", ADMIN_ID);
            return;
        }

        String nombre = adminNombre == null || adminNombre.isBlank()
                ? "Joaquin Rojas"
                : adminNombre.trim();

        usuarios.insertar(new UsuarioCuenta(
                ADMIN_ID,
                nombre,
                correo,
                encoder.encode(adminClave),
                Rol.ADMIN,
                faenaPorDefecto,
                null,
                true,
                System.currentTimeMillis()
        ));
        log.info("Administrador {} sembrado con correo {}", nombre, correo.toLowerCase(Locale.ROOT));
    }

    /**
     * Crea las cuentas de capataz y obrero para la demo. Se crean una sola vez y
     * se pueden usar desde el primer arranque de la base local.
     */
    private void sembrarCuentasDemo() {
        sembrarUsuarioDemo(CAPATAZ_ID, "Julian Silva", CAPATAZ_CORREO, Rol.CAPATAZ, null);
        String capatazAsignado = usuarios.buscarPorCorreo(CAPATAZ_CORREO)
                .map(UsuarioCuenta::id)
                .orElse(null);
        sembrarUsuarioDemo(OBRERO_ID, "Valentina Vargas", OBRERO_CORREO, Rol.OBRERO, capatazAsignado);
    }

    /**
     * Inserta una cuenta de demostracion si su correo y su id estan libres.
     */
    private void sembrarUsuarioDemo(
            String id,
            String nombre,
            String correo,
            Rol rol,
            String capatazId
    ) {
        String normalizado = AutenticacionServicio.normalizarCorreo(correo);
        if (normalizado == null || normalizado.isBlank()) {
            log.warn("El correo de la cuenta demo {} esta vacio; no se siembra", rol);
            return;
        }
        if (usuarios.buscarPorCorreo(normalizado).isPresent()) {
            return;
        }
        if (usuarios.buscarPorId(id).isPresent()) {
            log.warn("El id {} ya esta ocupado; no se siembra la cuenta {}", id, rol);
            return;
        }
        if (capatazId != null && usuarios.buscarPorId(capatazId).isEmpty()) {
            log.warn("No existe el capataz {} para la cuenta demo {}", capatazId, rol);
        }

        usuarios.insertar(new UsuarioCuenta(
                id,
                nombre,
                normalizado,
                encoder.encode(CLAVE_DEMO),
                rol,
                faenaPorDefecto,
                capatazId,
                true,
                System.currentTimeMillis()
        ));
        log.info("Cuenta demo {} sembrada con correo {}", rol, normalizado);
    }
}
