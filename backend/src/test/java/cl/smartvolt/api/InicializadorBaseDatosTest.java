package cl.smartvolt.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.sqlite.SQLiteDataSource;

import cl.smartvolt.api.config.InicializadorBaseDatos;
import cl.smartvolt.api.repositorio.faena.FaenaRepositorio;
import cl.smartvolt.api.repositorio.usuario.UsuarioRepositorio;

/**
 * Pruebas de arranque del esquema, sin levantar el contexto Spring completo.
 * Cubren una base nueva y la migracion de la tabla usuarios antigua.
 */
class InicializadorBaseDatosTest {

    @TempDir
    Path carpeta;

    @Test
    void baseNuevaCreaTablasYSiembraPerfiles() {
        SQLiteDataSource dataSource = dataSource("nueva.db");
        inicializador(dataSource).run(null);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        assertEquals(3, jdbc.queryForObject(
                "SELECT COUNT(*) FROM usuarios", Integer.class));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM faenas WHERE siteId = 'FAENA-DEMO-01'", Integer.class));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM asistencias", Integer.class));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM intentos_asistencia", Integer.class));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM solicitudes_horas_extra", Integer.class));

        List<String> columnas = columnasUsuarios(jdbc);
        assertFalse(columnas.contains("clavehash"));
        assertFalse(columnas.contains("clave"));
        assertFalse(columnas.contains("pin"));
        assertFalse(columnas.contains("pin"));
    }

    @Test
    void migraTablaAntiguaSinConservarHashesNiPerderDatos() {
        SQLiteDataSource dataSource = dataSource("antigua.db");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                CREATE TABLE usuarios (
                  id TEXT PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  correo TEXT NOT NULL UNIQUE,
                  claveHash TEXT NOT NULL,
                  pin TEXT NOT NULL,
                  rol TEXT NOT NULL,
                  faenaId TEXT NOT NULL,
                  capatazId TEXT,
                  activo INTEGER NOT NULL,
                  creadoMillis INTEGER NOT NULL
                )
                """);
        jdbc.update("""
                INSERT INTO usuarios
                    (id, nombre, correo, claveHash, pin, rol, faenaId, capatazId,
                     activo, creadoMillis)
                VALUES ('ADM-001', 'Administrador Antiguo', 'admin@antiguo.cl',
                        'hash-que-no-debe-quedar', '1234', 'ADMIN', 'FAENA-DEMO-01',
                        NULL, 1, 1700000000000)
                """);

        inicializador(dataSource).run(null);

        List<String> columnas = columnasUsuarios(jdbc);
        assertFalse(columnas.contains("clavehash"));
        assertFalse(columnas.contains("clave"));
        assertFalse(columnas.contains("pin"));

        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT nombre, correo, rol, faenaId, creadoMillis "
                        + "FROM usuarios WHERE id = 'ADM-001'");
        assertEquals("Administrador Antiguo", fila.get("nombre"));
        assertEquals("admin@antiguo.cl", fila.get("correo"));
        assertEquals("ADMIN", fila.get("rol"));
        assertEquals("FAENA-DEMO-01", fila.get("faenaId"));
        assertEquals(1700000000000L, fila.get("creadoMillis"));

        // El perfil demo no pisa el perfil real que ya existia.
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM usuarios WHERE id = 'ADM-001'", Integer.class));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM sqlite_master "
                        + "WHERE type = 'table' AND name = 'usuarios_legacy'",
                Integer.class));
    }

    @Test
    void migraTablaAntiguaSinColumnasOpcionales() {
        SQLiteDataSource dataSource = dataSource("antigua-minima.db");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                CREATE TABLE usuarios (
                  id TEXT PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  correo TEXT NOT NULL,
                  clave TEXT NOT NULL,
                  rol TEXT NOT NULL,
                  faenaId TEXT NOT NULL,
                  activo INTEGER NOT NULL
                )
                """);
        jdbc.update("""
                INSERT INTO usuarios (id, nombre, correo, clave, rol, faenaId, activo)
                VALUES ('USR-MIN', 'Usuario Minimo', 'minimo@antiguo.cl',
                        'clave-vieja', 'OBRERO', 'FAENA-DEMO-01', 1)
                """);

        inicializador(dataSource).run(null);

        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT nombre, capatazId, activo, creadoMillis "
                        + "FROM usuarios WHERE id = 'USR-MIN'");
        assertEquals("Usuario Minimo", fila.get("nombre"));
        assertEquals(null, fila.get("capatazId"));
        assertEquals(1, fila.get("activo"));
        assertNotNull(fila.get("creadoMillis"));
        assertTrue(((Number) fila.get("creadoMillis")).longValue() > 0);

        List<String> columnas = columnasUsuarios(jdbc);
        assertFalse(columnas.contains("clave"));
        assertFalse(columnas.contains("clavehash"));
    }

    @Test
    void completaEsquemaAntiguoSinColumnasNuevas() {
        SQLiteDataSource dataSource = dataSource("antigua-esquema.db");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                CREATE TABLE usuarios (
                  id TEXT PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  correo TEXT NOT NULL,
                  rol TEXT NOT NULL,
                  faenaId TEXT NOT NULL,
                  activo INTEGER NOT NULL
                )
                """);
        jdbc.update("""
                INSERT INTO usuarios (id, nombre, correo, rol, faenaId, activo)
                VALUES ('USR-ESQUEMA', 'Usuario Esquema', 'esquema@antiguo.cl',
                        'OBRERO', 'FAENA-DEMO-01', 1)
                """);

        inicializador(dataSource).run(null);

        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT nombre, capatazId, creadoMillis "
                        + "FROM usuarios WHERE id = 'USR-ESQUEMA'");
        assertEquals("Usuario Esquema", fila.get("nombre"));
        assertEquals(null, fila.get("capatazId"));
        assertNotNull(fila.get("creadoMillis"));
        assertTrue(((Number) fila.get("creadoMillis")).longValue() > 0);
    }

    private SQLiteDataSource dataSource(String archivo) {
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:" + carpeta.resolve(archivo).toAbsolutePath());
        return dataSource;
    }

    private InicializadorBaseDatos inicializador(SQLiteDataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        return new InicializadorBaseDatos(
                jdbc,
                new FaenaRepositorio(jdbc),
                new UsuarioRepositorio(jdbc),
                new DataSourceTransactionManager(dataSource),
                "FAENA-DEMO-01");
    }

    private List<String> columnasUsuarios(JdbcTemplate jdbc) {
        return jdbc.query(
                "PRAGMA table_info(usuarios)",
                (rs, numero) -> rs.getString("name").toLowerCase(Locale.ROOT));
    }
}
