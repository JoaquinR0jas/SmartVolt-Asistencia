package cl.smartvolt.api.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import cl.smartvolt.api.error.NoAutorizado;
import cl.smartvolt.api.error.Prohibido;
import cl.smartvolt.api.modelo.Rol;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.servicio.AutenticacionServicio;

/**
 * La lectura de la faena ya exige el Bearer del interceptor de autenticacion,
 * y editarla ademas exige rol ADMIN. Asi el SUPERVISOR no puede cambiar la
 * faena aunque conozca la ruta.
 */
@Component
public class AutorizacionFaenaInterceptor implements HandlerInterceptor {

    private final AutenticacionServicio autenticacion;

    public AutorizacionFaenaInterceptor(AutenticacionServicio autenticacion) {
        this.autenticacion = autenticacion;
    }

    /**
     * Solo revisa el PUT; el resto de metodos lo deja pasar al interceptor de
     * autenticacion. Para editar exige un usuario ADMIN.
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"PUT".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = AutenticacionServicio.tokenDeCabecera(request.getHeader("Authorization"));
        Usuario usuario = token == null
                ? null
                : autenticacion.usuarioDeToken(token).orElse(null);

        if (usuario == null) {
            throw new NoAutorizado("Debe iniciar sesion");
        }
        if (usuario.rol() != Rol.ADMIN) {
            throw new Prohibido("Solo un administrador puede editar la faena");
        }

        request.setAttribute(AutenticacionInterceptor.ATRIBUTO_USUARIO, usuario);
        request.setAttribute(AutenticacionInterceptor.ATRIBUTO_TOKEN, token);
        return true;
    }
}
