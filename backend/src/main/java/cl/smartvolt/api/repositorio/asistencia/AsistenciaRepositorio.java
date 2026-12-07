package cl.smartvolt.api.repositorio.asistencia;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.asistencia.Asistencia;

/**
 * Acceso a la tabla asistencias con JdbcTemplate.
 */
@Repository
public class AsistenciaRepositorio {

    private static final RowMapper<Asistencia> MAPEADOR = (rs, fila) -> new Asistencia(
            rs.getString("id"),
            rs.getString("workerId"),
            rs.getString("siteId"),
            rs.getLong("timestampMillis"),
            rs.getString("type"),
            rs.getObject("latitude") == null ? null : rs.getDouble("latitude"),
            rs.getObject("longitude") == null ? null : rs.getDouble("longitude"),
            rs.getObject("accuracyMeters") == null ? null : rs.getDouble("accuracyMeters"),
            rs.getString("beaconId"),
            rs.getObject("rssi") == null ? null : ((Number) rs.getObject("rssi")).intValue(),
            rs.getInt("mockSignal") == 1,
            rs.getString("syncState")
    );

    private final JdbcTemplate jdbc;

    public AsistenciaRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Lista asistencias con filtros opcionales de faena y trabajador. El WHERE
     * se arma por partes para no mandar condiciones vacias.
     */
    public List<Asistencia> listar(String siteId, String workerId) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, workerId, siteId, timestampMillis, type, latitude, longitude,
                       accuracyMeters, beaconId, rssi, mockSignal, syncState
                FROM asistencias
                """);
        List<Object> parametros = new ArrayList<>();
        List<String> condiciones = new ArrayList<>();

        if (siteId != null && !siteId.isBlank()) {
            condiciones.add("siteId = ?");
            parametros.add(siteId);
        }
        if (workerId != null && !workerId.isBlank()) {
            condiciones.add("workerId = ?");
            parametros.add(workerId);
        }
        if (!condiciones.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", condiciones));
        }
        sql.append(" ORDER BY timestampMillis DESC");

        return jdbc.query(sql.toString(), MAPEADOR, parametros.toArray());
    }

    /**
     * Revisa si el id ya esta usado antes de insertar.
     */
    public boolean existeId(String id) {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM asistencias WHERE id = ?", Integer.class, id);
        return cantidad != null && cantidad > 0;
    }

    /**
     * Guarda una marca del lote de sincronizacion. Si el id ya existe, SQLite
     * ignora la fila (INSERT OR IGNORE), de modo que reenviar el lote es
     * idempotente. Devuelve 1 si inserto y 0 si ya estaba.
     */
    public int insertarSiNoExiste(Asistencia asistencia) {
        return jdbc.update("""
                INSERT OR IGNORE INTO asistencias
                    (id, workerId, siteId, timestampMillis, type, latitude, longitude,
                     accuracyMeters, beaconId, rssi, mockSignal, syncState)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                asistencia.id(),
                asistencia.workerId(),
                asistencia.siteId(),
                asistencia.timestampMillis(),
                asistencia.type(),
                asistencia.latitude(),
                asistencia.longitude(),
                asistencia.accuracyMeters(),
                asistencia.beaconId(),
                asistencia.rssi(),
                asistencia.mockSignal() ? 1 : 0,
                asistencia.syncState()
        );
    }

    /**
     * Guarda una marca nueva. El id lo genera la app Android.
     */
    public void insertar(Asistencia asistencia) {
        jdbc.update("""
                INSERT INTO asistencias
                    (id, workerId, siteId, timestampMillis, type, latitude, longitude,
                     accuracyMeters, beaconId, rssi, mockSignal, syncState)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                asistencia.id(),
                asistencia.workerId(),
                asistencia.siteId(),
                asistencia.timestampMillis(),
                asistencia.type(),
                asistencia.latitude(),
                asistencia.longitude(),
                asistencia.accuracyMeters(),
                asistencia.beaconId(),
                asistencia.rssi(),
                asistencia.mockSignal() ? 1 : 0,
                asistencia.syncState()
        );
    }

    /**
     * Metodos de apoyo para las pruebas.
     */
    public void borrarTodas() {
        jdbc.update("DELETE FROM asistencias");
    }

    /**
     * Cuenta las asistencias guardadas.
     */
    public int contar() {
        Integer cantidad = jdbc.queryForObject("SELECT COUNT(*) FROM asistencias", Integer.class);
        return cantidad == null ? 0 : cantidad;
    }
}
