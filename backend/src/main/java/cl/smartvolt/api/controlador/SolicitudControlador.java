package cl.smartvolt.api.controlador;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.modelo.DecisionSolicitud;
import cl.smartvolt.api.modelo.SolicitudHoraExtra;
import cl.smartvolt.api.servicio.SolicitudServicio;

/**
 * Endpoints de las solicitudes de horas extra.
 */
@RestController
@RequestMapping("/api/solicitudes")
public class SolicitudControlador {

    private final SolicitudServicio servicio;

    public SolicitudControlador(SolicitudServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<SolicitudHoraExtra> listar(
            @RequestParam(required = false) String siteId,
            @RequestParam(required = false) String workerId) {
        return servicio.listar(siteId, workerId);
    }

    @PostMapping
    public ResponseEntity<SolicitudHoraExtra> crear(@RequestBody SolicitudHoraExtra solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.crear(solicitud));
    }

    @PatchMapping("/{approvalId}")
    public SolicitudHoraExtra decidir(
            @PathVariable String approvalId,
            @RequestBody DecisionSolicitud decision) {
        return servicio.actualizar(approvalId, decision);
    }
}
