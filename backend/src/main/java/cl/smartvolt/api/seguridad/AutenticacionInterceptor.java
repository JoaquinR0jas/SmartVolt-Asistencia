package cl.smartvolt.api.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import cl.smartvolt.api.error.NoAutorizado;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.servicio.AutenticacionServicio;

/**
 * Exige un token Bearer valido en las rutas protegidas.
 * Deja el usuario y el token en atributos de la peticion para los controladores.
 */
@Component
public class AutenticacionInterceptor implements HandlerInterceptor {

    public static final String ATRIBUTO_USUARIO = "usuarioActual";
    public static final String ATRIBUTO_TOKEN = "tokenActual";

    private final AutenticacionServicio autenticacion;

    public AutenticacionInterceptor(AutenticacionServicio autenticacion) {
        this.autenticacion = autenticacion;
    }

    /**
     * Lee el Bearer, busca el usuario y lo deja en la peticion. Si no hay token
     * o el usuario fue dado de baja, corta con 401.
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = AutenticacionServicio.tokenDeCabecera(request.getHeader("Authorization"));
        Usuario usuario = token == null
                ? null
                : autenticacion.usuarioDeToken(token).orElse(null);

        if (usuario == null || !usuario.activo()) {
            throw new NoAutorizado("Debe iniciar sesion");
        }

        request.setAttribute(ATRIBUTO_USUARIO, usuario);
        request.setAttribute(ATRIBUTO_TOKEN, token);
        return true;
    }
}
