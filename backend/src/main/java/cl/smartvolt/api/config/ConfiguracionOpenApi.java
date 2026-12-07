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
                        .version("2.1.0")
                        .description("""
                                Backend academico SmartVolt de sincronizacion. Entrega la faena, \
                                recibe los lotes de usuarios saneados, marcas, intentos fallidos \
                                de asistencia y solicitudes, y publica vistas JSON para revisar \
                                usuarios, asistencias, intentos y solicitudes desde el navegador. \
                                No hay login, tokens ni claves: la app sigue siendo la fuente de \
                                verdad y las claves nunca salen del telefono."""));
    }
}
