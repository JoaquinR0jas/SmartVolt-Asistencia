package cl.smartvolt.api.controlador;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.dto.LoginRespuesta;
import cl.smartvolt.api.dto.LoginSolicitud;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.servicio.AutenticacionServicio;

/**
 * Endpoints publicos de sesion. logout y me exigen Bearer.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthControlador {

    private final AutenticacionServicio autenticacion;

    public AuthControlador(AutenticacionServicio autenticacion) {
        this.autenticacion = autenticacion;
    }

    @PostMapping("/login")
    public LoginRespuesta login(@RequestBody LoginSolicitud solicitud) {
        return autenticacion.iniciarSesion(solicitud);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_TOKEN) String token) {
        autenticacion.cerrarSesion(token);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public Usuario me(
            @RequestAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO) Usuario usuario) {
        return usuario;
    }
}
