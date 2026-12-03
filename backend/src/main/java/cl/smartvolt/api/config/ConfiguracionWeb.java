package cl.smartvolt.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import cl.smartvolt.api.seguridad.AutenticacionInterceptor;

/**
 * Registra el interceptor de sesion solo donde se necesita. Las rutas de salud,
 * faenas, asistencias y solicitudes siguen abiertas.
 */
@Configuration
public class ConfiguracionWeb implements WebMvcConfigurer {

    private final AutenticacionInterceptor interceptor;

    public ConfiguracionWeb(AutenticacionInterceptor interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(interceptor)
                .addPathPatterns(
                        "/api/usuarios",
                        "/api/usuarios/**",
                        "/api/auth/me",
                        "/api/auth/logout",
                        "/api/auth/perfil"
                );
    }
}
