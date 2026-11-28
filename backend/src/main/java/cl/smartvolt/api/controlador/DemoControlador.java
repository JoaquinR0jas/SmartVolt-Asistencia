package cl.smartvolt.api.controlador;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.modelo.ResultadoSeed;
import cl.smartvolt.api.servicio.DemoServicio;

/**
 * Carga datos de ejemplo bajo demanda.
 */
@RestController
@RequestMapping("/api/demo")
public class DemoControlador {

    private final DemoServicio servicio;

    public DemoControlador(DemoServicio servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/seed")
    public ResultadoSeed sembrar() {
        return servicio.sembrar();
    }
}
