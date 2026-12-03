package cl.smartvolt.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Hash de claves con BCrypt. No se agrega spring-boot-starter-security para no
 * activar el filtro de seguridad por defecto: la autorizacion la resuelve el
 * interceptor de /api/usuarios.
 */
@Configuration
public class ConfiguracionSeguridad {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
