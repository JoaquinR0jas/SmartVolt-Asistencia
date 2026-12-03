package cl.smartvolt.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.seguridad.AutorizacionFaenaInterceptor;

/**
 * Registra los interceptores de sesion donde se necesitan. Salud, login,
 * registro y recuperacion siguen abiertos; asistencias, solicitudes, usuarios
 * y faenas exigen un Bearer valido. El PUT de faena ademas exige ADMIN.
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
                        "/api/auth/perfil",
                        "/api/asistencias",
                        "/api/asistencias/**",
                        "/api/solicitudes",
                        "/api/solicitudes/**",
                        "/api/faenas",
                        "/api/faenas/**"
                );
        registro.addInterceptor(faena)
                .addPathPatterns("/api/faenas/*");
    }
}
