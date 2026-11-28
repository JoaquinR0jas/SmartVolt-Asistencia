package cl.smartvolt.api.servicio;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.smartvolt.api.modelo.Asistencia;
import cl.smartvolt.api.modelo.ResultadoSeed;
import cl.smartvolt.api.modelo.SolicitudHoraExtra;
import cl.smartvolt.api.repositorio.AsistenciaRepositorio;
import cl.smartvolt.api.repositorio.SolicitudRepositorio;

/**
 * Carga los datos de ejemplo de noviembre de 2026.
 * Se usa al arrancar con SEED_DEMO=true y desde POST /api/demo/seed.
 */
@Service
public class DemoServicio {

    private final AsistenciaRepositorio asistencias;
    private final SolicitudRepositorio solicitudes;

    public DemoServicio(AsistenciaRepositorio asistencias, SolicitudRepositorio solicitudes) {
        this.asistencias = asistencias;
        this.solicitudes = solicitudes;
    }

    @Transactional
    public ResultadoSeed sembrar() {
        asistencias.borrarTodas();
        solicitudes.borrarTodas();

        asistenciasDemo().forEach(asistencias::insertar);
        solicitudesDemo().forEach(solicitudes::insertar);

        return new ResultadoSeed(asistencias.contar(), solicitudes.contar());
    }

    private List<Asistencia> asistenciasDemo() {
        return List.of(
                new Asistencia("A-01", "OP-001", "FAENA-DEMO-01",
                        fecha(2026, 11, 2, 8, 0), "CHECK_IN",
                        -33.3501, -70.5201, 5.0, "BEACON-01", -60, false, "SYNCED"),
                new Asistencia("A-02", "OP-001", "FAENA-DEMO-01",
                        fecha(2026, 11, 2, 17, 30), "CHECK_OUT",
                        -33.3503, -70.5202, 6.0, "BEACON-01", -63, false, "SYNCED"),
                new Asistencia("A-03", "OP-001", "FAENA-DEMO-01",
                        fecha(2026, 11, 3, 8, 0), "CHECK_IN",
                        -33.3500, -70.5200, 4.5, "BEACON-01", -58, false, "SYNCED"),
                new Asistencia("A-04", "OP-001", "FAENA-DEMO-01",
                        fecha(2026, 11, 3, 17, 35), "CHECK_OUT",
                        -33.3502, -70.5204, 7.0, "BEACON-01", -66, false, "PENDING"),
                new Asistencia("A-05", "OP-002", "FAENA-DEMO-01",
                        fecha(2026, 11, 4, 7, 55), "CHECK_IN",
                        -33.3499, -70.5199, 5.5, "BEACON-02", -61, false, "SYNCED"),
                new Asistencia("A-06", "OP-002", "FAENA-DEMO-01",
                        fecha(2026, 11, 4, 17, 20), "CHECK_OUT",
                        -33.3501, -70.5200, 6.5, "BEACON-02", -64, false, "SYNCED"),
                new Asistencia("A-07", "OP-001", "FAENA-DEMO-01",
                        fecha(2026, 11, 5, 8, 5), "CHECK_IN",
                        -33.3500, -70.5201, 5.0, "BEACON-01", -59, false, "PENDING")
        );
    }

    private List<SolicitudHoraExtra> solicitudesDemo() {
        return List.of(
                new SolicitudHoraExtra("OT-01", "OP-001", "FAENA-DEMO-01",
                        fecha(2026, 11, 5, 0, 0),
                        fecha(2026, 11, 5, 18, 0),
                        fecha(2026, 11, 5, 20, 0),
                        "ADMIN", "ADM-003", "APROBADA",
                        "Apoyo en cierre de turno", "Aprobada",
                        fecha(2026, 11, 5, 20, 10)),
                new SolicitudHoraExtra("OT-02", "OP-002", "FAENA-DEMO-01",
                        fecha(2026, 11, 6, 0, 0),
                        fecha(2026, 11, 6, 18, 0),
                        fecha(2026, 11, 6, 21, 0),
                        "ADMIN", "", "PENDIENTE",
                        "Reposicion de materiales", null,
                        fecha(2026, 11, 6, 12, 0)),
                new SolicitudHoraExtra("OT-03", "OP-001", "FAENA-DEMO-01",
                        fecha(2026, 11, 9, 0, 0),
                        fecha(2026, 11, 9, 18, 0),
                        fecha(2026, 11, 9, 20, 0),
                        "ADMIN", "ADM-003", "RECHAZADA",
                        "Apoyo administrativo", "Sin autorizacion previa",
                        fecha(2026, 11, 9, 10, 0))
        );
    }

    /**
     * Construye un instante en hora de Chile continental (UTC-3) sin depender
     * de la zona horaria del servidor.
     */
    private long fecha(int anio, int mes, int dia, int hora, int minuto) {
        return java.time.OffsetDateTime.of(
                anio, mes, dia, hora, minuto, 0, 0,
                java.time.ZoneOffset.ofHours(-3)
        ).toInstant().toEpochMilli();
    }
}
