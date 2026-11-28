package cl.smartvolt.api.servicio;

import java.util.List;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import cl.smartvolt.api.error.Conflicto;
import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.error.RecursoNoEncontrado;
import cl.smartvolt.api.modelo.DecisionSolicitud;
import cl.smartvolt.api.modelo.SolicitudHoraExtra;
import cl.smartvolt.api.repositorio.SolicitudRepositorio;

/**
 * Reglas de negocio de las solicitudes de horas extra.
 */
@Service
public class SolicitudServicio {

    private static final Set<String> ESTADOS = Set.of(
            "PENDIENTE", "APROBADA", "RECHAZADA", "CANCELADA");

    private final SolicitudRepositorio repositorio;

    public SolicitudServicio(SolicitudRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    public List<SolicitudHoraExtra> listar(String siteId, String workerId) {
        return repositorio.listar(siteId, workerId);
    }

    public SolicitudHoraExtra crear(SolicitudHoraExtra solicitud) {
        if (solicitud == null) {
            throw new DatosInvalidos("El cuerpo de la solicitud es obligatorio");
        }
        if (solicitud.approvalId() == null || solicitud.approvalId().isBlank()) {
            throw new DatosInvalidos("El approvalId es obligatorio");
        }
        if (solicitud.workerId() == null || solicitud.workerId().isBlank()) {
            throw new DatosInvalidos("El workerId es obligatorio");
        }
        if (solicitud.siteId() == null || solicitud.siteId().isBlank()) {
            throw new DatosInvalidos("El siteId es obligatorio");
        }
        if (solicitud.dateMillis() <= 0 || solicitud.authorizedStartMillis() <= 0) {
            throw new DatosInvalidos("La fecha y el inicio autorizado son obligatorios");
        }
        if (solicitud.authorizedEndMillis() <= solicitud.authorizedStartMillis()) {
            throw new DatosInvalidos("El fin autorizado debe ser posterior al inicio");
        }
        if (!ESTADOS.contains(solicitud.status())) {
            throw new DatosInvalidos("Estado de solicitud no permitido");
        }
        if (solicitud.approverRole() == null) {
            throw new DatosInvalidos("El approverRole es obligatorio");
        }
        if (solicitud.approverId() == null) {
            throw new DatosInvalidos("El approverId es obligatorio");
        }
        if (solicitud.createdAtMillis() <= 0) {
            throw new DatosInvalidos("El createdAtMillis es obligatorio");
        }
        if (repositorio.existeId(solicitud.approvalId())) {
            throw new Conflicto("La solicitud ya existe");
        }

        try {
            repositorio.insertar(solicitud);
        } catch (DataIntegrityViolationException ex) {
            throw new Conflicto("La solicitud ya existe");
        }
        return solicitud;
    }

    /**
     * Aplica una decision del administrador. Los campos que no vienen en el cuerpo
     * conservan el valor anterior.
     */
    public SolicitudHoraExtra actualizar(String approvalId, DecisionSolicitud decision) {
        if (decision == null) {
            throw new DatosInvalidos("El cuerpo de la decision es obligatorio");
        }
        if (!ESTADOS.contains(decision.status())) {
            throw new DatosInvalidos("Estado de solicitud no permitido");
        }

        SolicitudHoraExtra actual = repositorio.buscar(approvalId)
                .orElseThrow(() -> new RecursoNoEncontrado("La solicitud no existe"));

        String approverId = textoONull(decision.approverId(), actual.approverId());
        String approverRole = textoONull(decision.approverRole(), actual.approverRole());
        String decisionNote = decision.decisionNote() != null
                ? decision.decisionNote()
                : actual.decisionNote();

        repositorio.actualizarDecision(
                approvalId, decision.status(), approverId, decisionNote, approverRole);

        return repositorio.buscar(approvalId)
                .orElseThrow(() -> new RecursoNoEncontrado("La solicitud no existe"));
    }

    private String textoONull(String nuevo, String anterior) {
        return nuevo == null || nuevo.isBlank() ? anterior : nuevo;
    }
}
