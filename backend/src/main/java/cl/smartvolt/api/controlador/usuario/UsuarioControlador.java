package cl.smartvolt.api.controlador.usuario;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.dto.usuario.UsuarioVista;
import cl.smartvolt.api.servicio.usuario.UsuarioServicio;

/**
 * Vista publica de los perfiles saneados.
 *
 * GET /api/usuarios devuelve los datos visibles (id, nombre, correo, rol,
 * faena, capataz, activo, creadoMillis y fecha legible). No expone claves,
 * hashes ni PIN.
 */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioControlador {

    private final UsuarioServicio servicio;

    public UsuarioControlador(UsuarioServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<UsuarioVista> listar(
            @RequestParam(required = false) Integer limit) {
        return servicio.listar(limit).stream()
                .map(UsuarioVista::desde)
                .toList();
    }
}
