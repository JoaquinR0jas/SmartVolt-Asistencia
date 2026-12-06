package cl.smartvolt.api.controlador;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.modelo.Asistencia;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.servicio.AsistenciaServicio;

/**
 * Endpoints de las marcas de entrada y salida. El interceptor ya valido el
 * Bearer; el servicio aplica las reglas por rol.
 */
@RestController
@RequestMapping("/api/asistencias")
public class AsistenciaControlador {

    private final AsistenciaServicio servicio;

    public AsistenciaControlador(AsistenciaServicio servicio) {
        this.servicio = servicio;
    }

    /**
     * GET /api/asistencias: lista con filtros opcionales y aplica el alcance
     * por rol que resuelve el servicio.
     */
    @GetMapping
    public List<Asistencia> listar(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @RequestParam(required = false) String siteId,
            @RequestParam(required = false) String workerId) {
        return servicio.listar(actor, siteId, workerId);
    }

    /**
     * POST /api/asistencias: crea una marca y responde 201.
     */
    @PostMapping
    public ResponseEntity<Asistencia> crear(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @RequestBody Asistencia asistencia) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.crear(actor, asistencia));
    }
}
