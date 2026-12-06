package cl.smartvolt.api.controlador;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.dto.LoginRespuesta;
import cl.smartvolt.api.dto.LoginSolicitud;
import cl.smartvolt.api.dto.PerfilSolicitud;
import cl.smartvolt.api.dto.RecuperacionRespuesta;
import cl.smartvolt.api.dto.RecuperacionSolicitud;
import cl.smartvolt.api.dto.RegistroSolicitud;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.servicio.AutenticacionServicio;
import cl.smartvolt.api.servicio.UsuarioServicio;

/**
 * Endpoints de sesion. login, registro y recuperar son publicos; logout, me y
 * perfil exigen Bearer.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthControlador {

    private final AutenticacionServicio autenticacion;
    private final UsuarioServicio usuarios;

    public AuthControlador(AutenticacionServicio autenticacion, UsuarioServicio usuarios) {
        this.autenticacion = autenticacion;
        this.usuarios = usuarios;
    }

    /**
     * POST /api/auth/login: valida correo y clave y devuelve el token.
     */
    @PostMapping("/login")
    public LoginRespuesta login(@RequestBody LoginSolicitud solicitud) {
        return autenticacion.iniciarSesion(solicitud);
    }

    /**
     * POST /api/auth/registro: crea un OBRERO y devuelve su sesion.
     */
    @PostMapping("/registro")
    public ResponseEntity<LoginRespuesta> registro(@RequestBody RegistroSolicitud solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarios.registrar(solicitud));
    }

    /**
     * POST /api/auth/recuperar: genera una clave temporal para la demo.
     */
    @PostMapping("/recuperar")
    public RecuperacionRespuesta recuperar(@RequestBody RecuperacionSolicitud solicitud) {
        return usuarios.recuperar(solicitud);
    }

    /**
     * PUT /api/auth/perfil: cambia nombre, correo y clave del propio usuario.
     */
    @PutMapping("/perfil")
    public Usuario perfil(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario usuario,
            @RequestBody PerfilSolicitud solicitud) {
        return usuarios.actualizarPerfil(usuario, solicitud);
    }

    /**
     * POST /api/auth/logout: borra el token actual y responde 204.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_TOKEN) String token) {
        autenticacion.cerrarSesion(token);
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /api/auth/me: devuelve el usuario dueno del token.
     */
    @GetMapping("/me")
    public Usuario me(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario usuario) {
        return usuario;
    }
}
