package cl.smartvolt.api.controlador;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.dto.ActualizarUsuarioSolicitud;
import cl.smartvolt.api.dto.CrearUsuarioSolicitud;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.servicio.UsuarioServicio;

/**
 * Administracion de usuarios y consulta de cuadrillas.
 * El interceptor ya valido el Bearer; aqui se revisa el rol:
 * GET lo permite ADMIN y SUPERVISOR; POST, PUT y DELETE solo ADMIN.
 */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioControlador {

    private final UsuarioServicio servicio;

    public UsuarioControlador(UsuarioServicio servicio) {
        this.servicio = servicio;
    }

    /**
     * GET /api/usuarios: lista con filtros. ADMIN y SUPERVISOR pueden leer.
     */
    @GetMapping
    public List<Usuario> listar(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @RequestParam(required = false) String rol,
            @RequestParam(required = false) String capatazId) {
        servicio.exigirLecturaUsuarios(actor);
        return servicio.listar(rol, capatazId);
    }

    /**
     * GET /api/usuarios/cuadrilla/{capatazId}: obreros de un capataz.
     */
    @GetMapping("/cuadrilla/{capatazId}")
    public List<Usuario> cuadrilla(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @PathVariable String capatazId) {
        return servicio.cuadrilla(actor, capatazId);
    }

    /**
     * POST /api/usuarios: alta de usuario, solo ADMIN.
     */
    @PostMapping
    public ResponseEntity<Usuario> crear(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @RequestBody CrearUsuarioSolicitud solicitud) {
        servicio.exigirAdmin(actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.crear(actor, solicitud));
    }

    /**
     * PUT /api/usuarios/{id}: edicion, solo ADMIN.
     */
    @PutMapping("/{id}")
    public Usuario actualizar(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @PathVariable String id,
            @RequestBody ActualizarUsuarioSolicitud solicitud) {
        servicio.exigirAdmin(actor);
        return servicio.actualizar(id, solicitud);
    }

    /**
     * DELETE /api/usuarios/{id}: baja logica, solo ADMIN.
     */
    @DeleteMapping("/{id}")
    public Usuario darDeBaja(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario actor,
            @PathVariable String id) {
        servicio.exigirAdmin(actor);
        return servicio.darDeBaja(id);
    }
}
