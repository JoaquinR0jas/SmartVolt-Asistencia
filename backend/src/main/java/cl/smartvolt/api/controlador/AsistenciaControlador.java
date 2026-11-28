package cl.smartvolt.api.controlador;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.modelo.Asistencia;
import cl.smartvolt.api.servicio.AsistenciaServicio;

/**
 * Endpoints de las marcas de entrada y salida.
 */
@RestController
@RequestMapping("/api/asistencias")
public class AsistenciaControlador {

    private final AsistenciaServicio servicio;

    public AsistenciaControlador(AsistenciaServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<Asistencia> listar(
            @RequestParam(required = false) String siteId,
            @RequestParam(required = false) String workerId) {
        return servicio.listar(siteId, workerId);
    }

    @PostMapping
    public ResponseEntity<Asistencia> crear(@RequestBody Asistencia asistencia) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.crear(asistencia));
    }
}
