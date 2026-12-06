package cl.smartvolt.api.controlador;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.error.Prohibido;
import cl.smartvolt.api.modelo.Rol;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.seguridad.AutenticacionInterceptor;

/**
 * Comprobacion rapida de que el servicio esta arriba y diagnostico de la base
 * SQLite.
 */
@RestController
@RequestMapping("/api")
public class SaludControlador {

    private static final String PREFIJO_SQLITE = "jdbc:sqlite:";

    private final JdbcTemplate jdbc;
    private final DataSource dataSource;

    public SaludControlador(JdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    /**
     * Salud basica y publica. Solo comprueba que la conexion responda.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> salud() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("status", "ok"));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "error"));
        }
    }

    /**
     * Diagnostico de la base SQLite. Ahora exige Bearer de ADMIN porque muestra
     * la ruta real del archivo y cuantos usuarios hay. No incluye claves ni hashes.
     */
    @GetMapping("/health/db")
    public Map<String, Object> saludBaseDatos(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor) {
        if (actor == null || actor.rol() != Rol.ADMIN) {
            throw new Prohibido("Solo un administrador puede ver el diagnostico de la base");
        }
        Integer encontrada = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'usuarios'",
                Integer.class
        );
        boolean tablaUsuarios = encontrada != null && encontrada > 0;
        Long usuarios = tablaUsuarios
                ? jdbc.queryForObject("SELECT COUNT(*) FROM usuarios", Long.class)
                : 0L;

        return Map.of(
                "ruta", rutaBaseDatos(),
                "tablaUsuarios", tablaUsuarios,
                "usuarios", usuarios == null ? 0L : usuarios
        );
    }

    /**
     * Lee la URL real del DataSource y le saca el prefijo jdbc:sqlite.
     */
    private String rutaBaseDatos() {
        try (Connection conexion = dataSource.getConnection()) {
            String url = conexion.getMetaData().getURL();
            if (url == null) {
                return "desconocida";
            }
            return url.startsWith(PREFIJO_SQLITE)
                    ? url.substring(PREFIJO_SQLITE.length())
                    : url;
        } catch (SQLException error) {
            return "desconocida";
        }
    }
}
