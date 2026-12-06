package cl.smartvolt.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Configuracion de Swagger / OpenAPI.
 *
 * La idea es simple: dejar el titulo y la descripcion de la API, y agregar el
 * candado Bearer para poder pegar el token con el boton Authorize. Ver la
 * documentacion no necesita token; probar una ruta protegida si lo necesita.
 */
@Configuration
public class ConfiguracionOpenApi {

    private static final String ESQUEMA_BEARER = "bearerAuth";

    @Bean
    public OpenAPI smartVoltOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SmartVolt API")
                        .version("1.0.0")
                        .description("""
                                API del backend academico SmartVolt para asistencias, \
                                faenas, solicitudes de horas extra y usuarios. \
                                Para probar las rutas protegidas, primero haga login en \
                                POST /api/auth/login y pegue el token con Authorize."""))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_BEARER))
                .components(new Components().addSecuritySchemes(
                        ESQUEMA_BEARER,
                        new SecurityScheme()
                                .name(ESQUEMA_BEARER)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("UUID")
                                .description("Token devuelto por POST /api/auth/login")));
    }
}
