package cl.smartvolt.api.repositorio.vista;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import cl.smartvolt.api.dto.asistencia.AsistenciaVista;
import cl.smartvolt.api.dto.comun.FechasApi;
import cl.smartvolt.api.dto.intento.IntentoVista;
import cl.smartvolt.api.dto.solicitud.SolicitudVista;
import cl.smartvolt.api.error.DatosInvalidos;

/**
 * Consultas de solo lectura para las vistas JSON publicas.
 *
 * Se hace LEFT JOIN con usuarios para mostrar el nombre del trabajador. Si el
 * perfil aun no se sincronizo, se usa el id como respaldo para no perder la
 * fila. No se leen ni se devuelven claves.
 */
@Repository
public class VistaRepositorio {

    private static final int LIMITE_POR_DEFECTO = 500;
    private static final int LIMITE_MAXIMO = 1000;

    private static final RowMapper<AsistenciaVista> MAPEADOR_ASISTENCIA = (rs, fila) -> {
        long millis = rs.getLong("timestampMillis");
        return new AsistenciaVista(
                rs.getString("id"),
                rs.getString("workerId"),
                rs.getString("workerNombre"),
                rs.getString("siteId"),
                millis,
                FechasApi.legible(millis),
                rs.getString("type"),
                rs.getObject("latitude") == null ? null : rs.getDouble("latitude"),
                rs.getObject("longitude") == null ? null : rs.getDouble("longitude"),
                rs.getObject("accuracyMeters") == null ? null : rs.getDouble("accuracyMeters"),
                rs.getString("beaconId"),
                rs.getObject("rssi") == null ? null : ((Number) rs.getObject("rssi")).intValue(),
                rs.getInt("mockSignal") == 1,
                rs.getString("syncState")
        );
    };

    private static final RowMapper<IntentoVista> MAPEADOR_INTENTO = (rs, fila) -> {
        long millis = rs.getLong("timestampMillis");
        return new IntentoVista(
                rs.getString("id"),
                rs.getString("workerId"),
                rs.getString("workerNombre"),
                rs.getString("siteId"),
                millis,
                FechasApi.legible(millis),
                rs.getString("type"),
                rs.getString("reason"),
                rs.getObject("latitude") == null ? null : rs.getDouble("latitude"),
                rs.getObject("longitude") == null ? null : rs.getDouble("longitude"),
                rs.getObject("accuracyMeters") == null ? null : rs.getDouble("accuracyMeters"),
                rs.getString("beaconId"),
                rs.getString("syncState")
        );
    };

    private static final RowMapper<SolicitudVista> MAPEADOR_SOLICITUD = (rs, fila) -> {
        long fecha = rs.getLong("dateMillis");
        long inicio = rs.getLong("authorizedStartMillis");
        long fin = rs.getLong("authorizedEndMillis");
        long creada = rs.getLong("createdAtMillis");
        return new SolicitudVista(
                rs.getString("approvalId"),
                rs.getString("workerId"),
                rs.getString("workerNombre"),
                rs.getString("siteId"),
                fecha,
                FechasApi.fechaCalendario(fecha),
                inicio,
                FechasApi.legible(inicio),
                fin,
                FechasApi.legible(fin),
                rs.getString("approverRole"),
                rs.getString("approverId"),
                rs.getString("approverNombre"),
                rs.getString("status"),
                rs.getString("reason"),
                rs.getString("decisionNote"),
                creada,
                FechasApi.legible(creada)
        );
    };

    private final JdbcTemplate jdbc;

    public VistaRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<AsistenciaVista> listarAsistencias(String siteId, String workerId) {
        return listarAsistencias(siteId, workerId, null);
    }

    public List<AsistenciaVista> listarAsistencias(String siteId, String workerId, Integer limite) {
        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.workerId,
                       COALESCE(u.nombre, a.workerId) AS workerNombre,
                       a.siteId, a.timestampMillis, a.type, a.latitude, a.longitude,
                       a.accuracyMeters, a.beaconId, a.rssi, a.mockSignal, a.syncState
                FROM asistencias a
                LEFT JOIN usuarios u ON u.id = a.workerId
                """);
        List<Object> parametros = new ArrayList<>();
        List<String> condiciones = new ArrayList<>();

        if (siteId != null && !siteId.isBlank()) {
            condiciones.add("a.siteId = ?");
            parametros.add(siteId.trim());
        }
        if (workerId != null && !workerId.isBlank()) {
            condiciones.add("a.workerId = ?");
            parametros.add(workerId.trim());
        }
        if (!condiciones.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", condiciones));
        }
        // Primero la marca mas reciente; el id desempata para un orden estable.
        sql.append(" ORDER BY a.timestampMillis DESC, a.id DESC");
        sql.append(" LIMIT ?");
        parametros.add(limite(limite));

        return jdbc.query(sql.toString(), MAPEADOR_ASISTENCIA, parametros.toArray());
    }

    public List<IntentoVista> listarIntentos(String siteId, String workerId) {
        return listarIntentos(siteId, workerId, null);
    }

    public List<IntentoVista> listarIntentos(String siteId, String workerId, Integer limite) {
        StringBuilder sql = new StringBuilder("""
                SELECT i.id, i.workerId,
                       COALESCE(u.nombre, i.workerId) AS workerNombre,
                       i.siteId, i.timestampMillis, i.type, i.reason, i.latitude,
                       i.longitude, i.accuracyMeters, i.beaconId, i.syncState
                FROM intentos_asistencia i
                LEFT JOIN usuarios u ON u.id = i.workerId
                """);
        List<Object> parametros = new ArrayList<>();
        List<String> condiciones = new ArrayList<>();

        if (siteId != null && !siteId.isBlank()) {
            condiciones.add("i.siteId = ?");
            parametros.add(siteId.trim());
        }
        if (workerId != null && !workerId.isBlank()) {
            condiciones.add("i.workerId = ?");
            parametros.add(workerId.trim());
        }
        if (!condiciones.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", condiciones));
        }
        sql.append(" ORDER BY i.timestampMillis DESC, i.id DESC");
        sql.append(" LIMIT ?");
        parametros.add(limite(limite));

        return jdbc.query(sql.toString(), MAPEADOR_INTENTO, parametros.toArray());
    }

    public List<SolicitudVista> listarSolicitudes(String siteId, String workerId) {
        return listarSolicitudes(siteId, workerId, null);
    }

    public List<SolicitudVista> listarSolicitudes(String siteId, String workerId, Integer limite) {
        StringBuilder sql = new StringBuilder("""
                SELECT s.approvalId, s.workerId,
                       COALESCE(t.nombre, s.workerId) AS workerNombre,
                       s.siteId, s.dateMillis, s.authorizedStartMillis,
                       s.authorizedEndMillis, s.approverRole, s.approverId,
                       COALESCE(ap.nombre, NULLIF(s.approverId, '')) AS approverNombre,
                       s.status, s.reason, s.decisionNote, s.createdAtMillis
                FROM solicitudes_horas_extra s
                LEFT JOIN usuarios t ON t.id = s.workerId
                LEFT JOIN usuarios ap ON ap.id = s.approverId
                """);
        List<Object> parametros = new ArrayList<>();
        List<String> condiciones = new ArrayList<>();

        if (siteId != null && !siteId.isBlank()) {
            condiciones.add("s.siteId = ?");
            parametros.add(siteId.trim());
        }
        if (workerId != null && !workerId.isBlank()) {
            condiciones.add("s.workerId = ?");
            parametros.add(workerId.trim());
        }
        if (!condiciones.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", condiciones));
        }
        sql.append(" ORDER BY s.createdAtMillis DESC, s.approvalId DESC");
        sql.append(" LIMIT ?");
        parametros.add(limite(limite));

        return jdbc.query(sql.toString(), MAPEADOR_SOLICITUD, parametros.toArray());
    }

    private int limite(Integer limite) {
        if (limite == null) {
            return LIMITE_POR_DEFECTO;
        }
        if (limite < 1 || limite > LIMITE_MAXIMO) {
            throw new DatosInvalidos(
                    "El limite debe estar entre 1 y " + LIMITE_MAXIMO);
        }
        return limite;
    }
}
