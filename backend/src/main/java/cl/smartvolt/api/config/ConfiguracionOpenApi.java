package cl.smartvolt.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/**
 * Configuracion de Swagger / OpenAPI.
 *
 * La API es publica, asi que no hay esquema de seguridad ni boton Authorize.
 * La documentacion sirve para revisar y probar las rutas de sincronizacion.
 */
@Configuration
public class ConfiguracionOpenApi {

    @Bean
    public OpenAPI smartVoltOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SmartVolt API")
                        .version("2.0.0")
                        .description("""
                                Backend academico SmartVolt reducido a sincronizacion. \
                                Entrega la faena y recibe los lotes de marcas y solicitudes \
                                que la app guardo sin conexion. No hay login, tokens ni \
                                usuarios remotos; todas las rutas son publicas."""));
    }
}
