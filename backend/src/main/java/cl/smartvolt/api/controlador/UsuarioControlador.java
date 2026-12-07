package cl.smartvolt.api.controlador;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.servicio.UsuarioServicio;

/**
 * Vista publica de los perfiles saneados.
 *
 * GET /api/usuarios devuelve los datos visibles (id, nombre, correo, rol,
 * faena, capataz, activo y creadoMillis). No expone claves, hashes ni PIN.
 */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioControlador {

    private final UsuarioServicio servicio;

    public UsuarioControlador(UsuarioServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<Usuario> listar() {
        return servicio.listar();
    }
}
