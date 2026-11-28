package cl.smartvolt.api.repositorio;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.SolicitudHoraExtra;

/**
 * Acceso a la tabla solicitudes_horas_extra con JdbcTemplate.
 */
@Repository
public class SolicitudRepositorio {

    private static final RowMapper<SolicitudHoraExtra> MAPEADOR = (rs, fila) -> new SolicitudHoraExtra(
            rs.getString("approvalId"),
            rs.getString("workerId"),
            rs.getString("siteId"),
            rs.getLong("dateMillis"),
            rs.getLong("authorizedStartMillis"),
            rs.getLong("authorizedEndMillis"),
            rs.getString("approverRole"),
            rs.getString("approverId"),
            rs.getString("status"),
            rs.getString("reason"),
            rs.getString("decisionNote"),
            rs.getLong("createdAtMillis")
    );

    private final JdbcTemplate jdbc;

    public SolicitudRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<SolicitudHoraExtra> listar(String siteId, String workerId) {
        StringBuilder sql = new StringBuilder("""
                SELECT approvalId, workerId, siteId, dateMillis, authorizedStartMillis,
                       authorizedEndMillis, approverRole, approverId, status, reason,
                       decisionNote, createdAtMillis
                FROM solicitudes_horas_extra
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
        sql.append(" ORDER BY createdAtMillis DESC");

        return jdbc.query(sql.toString(), MAPEADOR, parametros.toArray());
    }

    public Optional<SolicitudHoraExtra> buscar(String approvalId) {
        return jdbc.query("""
                        SELECT approvalId, workerId, siteId, dateMillis, authorizedStartMillis,
                               authorizedEndMillis, approverRole, approverId, status, reason,
                               decisionNote, createdAtMillis
                        FROM solicitudes_horas_extra
                        WHERE approvalId = ?
                        """,
                MAPEADOR,
                approvalId
        ).stream().findFirst();
    }

    public boolean existeId(String approvalId) {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM solicitudes_horas_extra WHERE approvalId = ?",
                Integer.class,
                approvalId
        );
        return cantidad != null && cantidad > 0;
    }

    public void insertar(SolicitudHoraExtra solicitud) {
        jdbc.update("""
                INSERT INTO solicitudes_horas_extra
                    (approvalId, workerId, siteId, dateMillis, authorizedStartMillis,
                     authorizedEndMillis, approverRole, approverId, status, reason,
                     decisionNote, createdAtMillis)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                solicitud.approvalId(),
                solicitud.workerId(),
                solicitud.siteId(),
                solicitud.dateMillis(),
                solicitud.authorizedStartMillis(),
                solicitud.authorizedEndMillis(),
                solicitud.approverRole(),
                solicitud.approverId(),
                solicitud.status(),
                solicitud.reason(),
                solicitud.decisionNote(),
                solicitud.createdAtMillis()
        );
    }

    public void actualizarDecision(String approvalId, String status, String approverId,
                                   String decisionNote, String approverRole) {
        jdbc.update("""
                UPDATE solicitudes_horas_extra
                SET status = ?, approverId = ?, decisionNote = ?, approverRole = ?
                WHERE approvalId = ?
                """,
                status,
                approverId,
                decisionNote,
                approverRole,
                approvalId
        );
    }

    public void borrarTodas() {
        jdbc.update("DELETE FROM solicitudes_horas_extra");
    }

    public int contar() {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM solicitudes_horas_extra", Integer.class);
        return cantidad == null ? 0 : cantidad;
    }
}
