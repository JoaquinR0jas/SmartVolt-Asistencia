package cl.smartvolt.api.controlador;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.dto.FaenaSolicitud;
import cl.smartvolt.api.modelo.Faena;
import cl.smartvolt.api.servicio.FaenaServicio;

/**
 * Endpoints de la faena (sitio de trabajo).
 */
@RestController
@RequestMapping("/api/faenas")
public class FaenaControlador {

    private final FaenaServicio servicio;

    public FaenaControlador(FaenaServicio servicio) {
        this.servicio = servicio;
    }

    /**
     * GET /api/faenas/{siteId}: devuelve la faena o 404.
     */
    @GetMapping("/{siteId}")
    public Faena obtener(@PathVariable String siteId) {
        return servicio.obtener(siteId);
    }

    /**
     * PUT /api/faenas/{siteId}: guarda la faena. Ya paso por el interceptor,
     * asi que aca solo se llama al servicio.
     */
    @PutMapping("/{siteId}")
    public Faena guardar(@PathVariable String siteId, @RequestBody FaenaSolicitud faena) {
        return servicio.guardar(siteId, faena);
    }
}
