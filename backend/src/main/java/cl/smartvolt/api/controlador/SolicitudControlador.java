package cl.smartvolt.api.controlador;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.modelo.DecisionSolicitud;
import cl.smartvolt.api.modelo.SolicitudHoraExtra;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.servicio.SolicitudServicio;

/**
 * Endpoints de las solicitudes de horas extra. El interceptor ya valido el
 * Bearer; el servicio aplica las reglas por rol.
 */
@RestController
@RequestMapping("/api/solicitudes")
public class SolicitudControlador {

    private final SolicitudServicio servicio;

    public SolicitudControlador(SolicitudServicio servicio) {
        this.servicio = servicio;
    }

    /**
     * GET /api/solicitudes: lista segun el rol del usuario del token.
     */
    @GetMapping
    public List<SolicitudHoraExtra> listar(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @RequestParam(required = false) String siteId,
            @RequestParam(required = false) String workerId) {
        return servicio.listar(actor, siteId, workerId);
    }

    /**
     * POST /api/solicitudes: solo un OBRERO crea; nace PENDIENTE.
     */
    @PostMapping
    public ResponseEntity<SolicitudHoraExtra> crear(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @RequestBody SolicitudHoraExtra solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.crear(actor, solicitud));
    }

    /**
     * PATCH /api/solicitudes/{approvalId}: solo ADMIN aprueba o rechaza.
     */
    @PatchMapping("/{approvalId}")
    public SolicitudHoraExtra decidir(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @PathVariable String approvalId,
            @RequestBody DecisionSolicitud decision) {
        return servicio.actualizar(actor, approvalId, decision);
    }
}
