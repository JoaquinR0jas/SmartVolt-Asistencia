package cl.smartvolt.api.repositorio.intento;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.intento.IntentoAsistencia;

/**
 * Acceso a la tabla intentos_asistencia con JdbcTemplate.
 *
 * Los intentos no llevan claves ni datos de autenticacion: solo el motivo del
 * bloqueo y los datos de ubicacion que alcanzo a leer la app.
 */
@Repository
public class IntentoAsistenciaRepositorio {

    private static final RowMapper<IntentoAsistencia> MAPEADOR = (rs, fila) -> new IntentoAsistencia(
            rs.getString("id"),
            rs.getString("workerId"),
            rs.getString("siteId"),
            rs.getLong("timestampMillis"),
            rs.getString("type"),
            rs.getString("reason"),
            rs.getObject("latitude") == null ? null : rs.getDouble("latitude"),
            rs.getObject("longitude") == null ? null : rs.getDouble("longitude"),
            rs.getObject("accuracyMeters") == null ? null : rs.getDouble("accuracyMeters"),
            rs.getString("beaconId"),
            rs.getString("syncState")
    );

    private final JdbcTemplate jdbc;

    public IntentoAsistenciaRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<IntentoAsistencia> listar() {
        return jdbc.query("""
                SELECT id, workerId, siteId, timestampMillis, type, reason,
                       latitude, longitude, accuracyMeters, beaconId, syncState
                FROM intentos_asistencia
                ORDER BY timestampMillis DESC
                """, MAPEADOR);
    }

    /**
     * Guarda un intento del lote de sincronizacion. Si el id ya existe, SQLite
     * ignora la fila (INSERT OR IGNORE), de modo que reenviar el lote es
     * idempotente. Devuelve 1 si inserto y 0 si ya estaba.
     */
    public int insertarSiNoExiste(IntentoAsistencia intento) {
        return jdbc.update("""
                INSERT OR IGNORE INTO intentos_asistencia
                    (id, workerId, siteId, timestampMillis, type, reason,
                     latitude, longitude, accuracyMeters, beaconId, syncState)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                intento.id(),
                intento.workerId(),
                intento.siteId(),
                intento.timestampMillis(),
                intento.type(),
                intento.reason(),
                intento.latitude(),
                intento.longitude(),
                intento.accuracyMeters(),
                intento.beaconId(),
                intento.syncState()
        );
    }

    public void borrarTodos() {
        jdbc.update("DELETE FROM intentos_asistencia");
    }

    public int contar() {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM intentos_asistencia", Integer.class);
        return cantidad == null ? 0 : cantidad;
    }
}
