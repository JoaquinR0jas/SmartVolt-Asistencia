package cl.smartvolt.api.controlador;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Comprobacion rapida de que el servicio esta arriba.
 */
@RestController
@RequestMapping("/api")
public class SaludControlador {

    @GetMapping("/health")
    public Map<String, String> salud() {
        return Map.of("status", "ok");
    }
}
