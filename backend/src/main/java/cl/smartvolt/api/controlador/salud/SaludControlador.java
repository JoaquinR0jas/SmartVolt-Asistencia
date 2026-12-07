package cl.smartvolt.api.controlador.salud;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Comprobacion rapida de que el servicio esta arriba. Es la ruta que usan el
 * healthcheck de Docker Compose y Render.
 */
@RestController
@RequestMapping("/api")
public class SaludControlador {

    /**
     * GET /api/health: respuesta fija y publica.
     */
    @GetMapping("/health")
    public Map<String, String> salud() {
        return Map.of("status", "ok");
    }
}
