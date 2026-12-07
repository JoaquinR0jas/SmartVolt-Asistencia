package cl.smartvolt.api.repositorio.solicitud;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.modelo.solicitud.SolicitudHoraExtra;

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

    /**
     * Lista solicitudes y arma el WHERE solo con los filtros que vienen.
     * El orden es del mas nuevo al mas antiguo, como lo muestra la app.
     */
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

    /**
     * Busca una solicitud por su approvalId. Vacio significa que no existe.
     */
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

    /**
     * Sirve para responder 409 antes de intentar el INSERT.
     */
    public boolean existeId(String approvalId) {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM solicitudes_horas_extra WHERE approvalId = ?",
                Integer.class,
                approvalId
        );
        return cantidad != null && cantidad > 0;
    }

    /**
     * Guarda una solicitud del lote de sincronizacion. Si el approvalId ya
     * existe se actualizan sus campos: la app es la fuente de verdad y una
     * decision (APROBADA/RECHAZADA) tambien se reenvia con el mismo id.
     * Reenviar el mismo lote no duplica filas.
     */
    public int insertarSiNoExiste(SolicitudHoraExtra solicitud) {
        return jdbc.update("""
                INSERT INTO solicitudes_horas_extra
                    (approvalId, workerId, siteId, dateMillis, authorizedStartMillis,
                     authorizedEndMillis, approverRole, approverId, status, reason,
                     decisionNote, createdAtMillis)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(approvalId) DO UPDATE SET
                    workerId = excluded.workerId,
                    siteId = excluded.siteId,
                    dateMillis = excluded.dateMillis,
                    authorizedStartMillis = excluded.authorizedStartMillis,
                    authorizedEndMillis = excluded.authorizedEndMillis,
                    approverRole = excluded.approverRole,
                    approverId = excluded.approverId,
                    status = excluded.status,
                    reason = excluded.reason,
                    decisionNote = excluded.decisionNote,
                    createdAtMillis = excluded.createdAtMillis
                WHERE solicitudes_horas_extra.status = 'PENDIENTE'
                   OR excluded.status <> 'PENDIENTE'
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

    /**
     * Inserta una solicitud nueva. El approvalId es la clave primaria.
     */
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

    /**
     * Cambia el estado solo si la solicitud sigue PENDIENTE. Devuelve cuantas
     * filas se actualizaron: 0 significa que otro usuario la decidio primero.
     */
    public int actualizarDecision(String approvalId, String status, String approverId,
                                  String decisionNote, String approverRole) {
        return jdbc.update("""
                UPDATE solicitudes_horas_extra
                SET status = ?, approverId = ?, decisionNote = ?, approverRole = ?
                WHERE approvalId = ? AND status = 'PENDIENTE'
                """,
                status,
                approverId,
                decisionNote,
                approverRole,
                approvalId
        );
    }

    /**
     * Metodos usados por las pruebas para dejar la tabla limpia.
     */
    public void borrarTodas() {
        jdbc.update("DELETE FROM solicitudes_horas_extra");
    }

    /**
     * Cuenta las solicitudes guardadas, util para pruebas.
     */
    public int contar() {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM solicitudes_horas_extra", Integer.class);
        return cantidad == null ? 0 : cantidad;
    }
}
