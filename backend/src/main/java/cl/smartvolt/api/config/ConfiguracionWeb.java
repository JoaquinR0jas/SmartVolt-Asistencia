package cl.smartvolt.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import cl.smartvolt.api.seguridad.AutenticacionInterceptor;
import cl.smartvolt.api.seguridad.AutorizacionFaenaInterceptor;

/**
 * Registra los interceptores de sesion donde se necesitan. Salud, login,
 * registro, recuperacion y la documentacion Swagger siguen abiertos;
 * asistencias, solicitudes, usuarios, faenas y /api/health/db exigen un Bearer
 * valido. El PUT de faena ademas exige ADMIN.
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

    /**
     * Aqui se decide que rutas pasan por el interceptor. Las de Swagger no se
     * agregan, y ademas se excluyen por si algun dia se amplia el patron.
     */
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
                        "/api/faenas/**",
                        "/api/health/db"
                )
                .excludePathPatterns(
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs",
                        "/v3/api-docs/**"
                );
        registro.addInterceptor(faena)
                .addPathPatterns("/api/faenas/*");
    }
}
