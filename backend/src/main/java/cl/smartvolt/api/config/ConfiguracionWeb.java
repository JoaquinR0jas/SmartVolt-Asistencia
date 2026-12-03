package cl.smartvolt.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.seguridad.AutorizacionFaenaInterceptor;

/**
 * Registra los interceptores de sesion donde se necesitan. Salud, asistencias y
 * solicitudes siguen abiertas; la lectura de faenas tambien, pero su PUT exige
 * ADMIN.
 */
@Configuration
public class ConfiguracionWeb implements WebMvcConfigurer {

    private final AutenticacionInterceptor interceptor;
    private final AutorizacionFaenaInterceptor faena;

    public ConfiguracionWeb(
            AutenticacionInterceptor interceptor,
            AutorizacionFaenaInterceptor faena) {
        this.interceptor = interceptor;
        this.faena = faena;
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
        registro.addInterceptor(faena)
                .addPathPatterns("/api/faenas/*");
    }
}
