package cl.smartvolt.api.controlador.faena;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.modelo.faena.Faena;
import cl.smartvolt.api.servicio.faena.FaenaServicio;

/**
 * Lectura de la faena (sitio de trabajo). La app la refresca desde aca cuando
 * hay red; la escritura llega por PUT /api/sync/faena.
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
}
