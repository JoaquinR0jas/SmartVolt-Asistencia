package cl.smartvolt.api;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pruebas de autenticacion, usuarios y cuadrillas con una base SQLite temporal.
 * El administrador lo siembra InicializadorBaseDatos al arrancar el contexto.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UsuarioApiTest {

    private static final Path BASE_TEMPORAL = crearBaseTemporal();
    private static final String ADMIN_CORREO = "joaq.rojasl@duocuc.cl";
    private static final String ADMIN_CLAVE = "admin1234";

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("smartvolt.db-path", BASE_TEMPORAL::toString);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void limpiarUsuarios() {
        jdbc.update("DELETE FROM usuarios WHERE correo <> ?", ADMIN_CORREO);
    }

    @Test
    void loginCorrectoDevuelveTokenYUsuarioSinClave() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "joaq.rojasl@duocuc.cl", "clave": "admin1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.usuario.id").value("ADM-001"))
                .andExpect(jsonPath("$.usuario.nombre").value("Joaquin Rojas"))
                .andExpect(jsonPath("$.usuario.correo").value(ADMIN_CORREO))
                .andExpect(jsonPath("$.usuario.rol").value("ADMIN"))
                .andExpect(jsonPath("$.usuario.faenaId").value("FAENA-DEMO-01"))
                .andExpect(jsonPath("$.usuario.capatazId").doesNotExist())
                .andExpect(jsonPath("$.usuario.activo").value(true))
                .andExpect(jsonPath("$.usuario.claveHash").doesNotExist());
    }

    @Test
    void loginConClaveIncorrectaResponde401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "joaq.rojasl@duocuc.cl", "clave": "clave-mala"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Correo o clave incorrectos"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "no.existe@smartvolt.cl", "clave": "admin1234"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Correo o clave incorrectos"));
    }

    @Test
    void crearCapatazDevuelveUsuarioSinClave() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Carlos Capataz",
                                  "correo": "capataz1@smartvolt.cl",
                                  "clave": "capataz123",
                                  "rol": "CAPATAZ",
                                  "capatazId": null
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.nombre").value("Carlos Capataz"))
                .andExpect(jsonPath("$.correo").value("capataz1@smartvolt.cl"))
                .andExpect(jsonPath("$.rol").value("CAPATAZ"))
                .andExpect(jsonPath("$.faenaId").value("FAENA-DEMO-01"))
                .andExpect(jsonPath("$.capatazId").doesNotExist())
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.clave").doesNotExist())
                .andExpect(jsonPath("$.claveHash").doesNotExist());
    }

    @Test
    void crearObreroAsignadoACapataz() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz2@smartvolt.cl", "capataz123");

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Pedro Obrero",
                                  "correo": "obrero1@smartvolt.cl",
                                  "clave": "obrero123",
                                  "rol": "OBRERO",
                                  "capatazId": "%s"
                                }
                                """.formatted(capatazId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("OBRERO"))
                .andExpect(jsonPath("$.capatazId").value(capatazId))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.claveHash").doesNotExist());
    }

    @Test
    void listarUsuariosConFiltrosDeRolYCapataz() throws Exception {
        String token = tokenAdmin();
        String capataz1 = crearCapataz(token, "capataz.a@smartvolt.cl", "capataz123");
        String capataz2 = crearCapataz(token, "capataz.b@smartvolt.cl", "capataz123");
        crearObrero(token, "obrero.a@smartvolt.cl", "obrero123", capataz1);
        crearObrero(token, "obrero.b@smartvolt.cl", "obrero123", capataz2);

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .param("rol", "OBRERO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].rol").value("OBRERO"))
                .andExpect(jsonPath("$[1].rol").value("OBRERO"));

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .param("capatazId", capataz1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].correo").value("obrero.a@smartvolt.cl"));

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .param("rol", "CAPATAZ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .param("rol", "TRABAJADOR"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void capatazVeSuCuadrillaYAdminTambien() throws Exception {
        String token = tokenAdmin();
        String capataz1 = crearCapataz(token, "capataz.c@smartvolt.cl", "capataz123");
        String capataz2 = crearCapataz(token, "capataz.d@smartvolt.cl", "capataz123");
        crearObrero(token, "obrero.cuadrilla@smartvolt.cl", "obrero123", capataz1);

        mockMvc.perform(get("/api/usuarios/cuadrilla/" + capataz1)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].correo").value("obrero.cuadrilla@smartvolt.cl"))
                .andExpect(jsonPath("$[0].capatazId").value(capataz1));

        String tokenCapataz = token("capataz.c@smartvolt.cl", "capataz123");
        mockMvc.perform(get("/api/usuarios/cuadrilla/" + capataz1)
                        .header("Authorization", "Bearer " + tokenCapataz))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/usuarios/cuadrilla/" + capataz1)
                        .header("Authorization", "Bearer " + token("capataz.d@smartvolt.cl", "capataz123")))
                .andExpect(status().isForbidden());

        String tokenObrero = token("obrero.cuadrilla@smartvolt.cl", "obrero123");
        mockMvc.perform(get("/api/usuarios/cuadrilla/" + capataz1)
                        .header("Authorization", "Bearer " + tokenObrero))
                .andExpect(status().isForbidden());

        assertNotNull(capataz2);
    }

    @Test
    void obreroRecibe403EnEndpointsDeAdministracion() throws Exception {
        String tokenAdmin = tokenAdmin();
        String capatazId = crearCapataz(tokenAdmin, "capataz.e@smartvolt.cl", "capataz123");
        crearObrero(tokenAdmin, "obrero.e@smartvolt.cl", "obrero123", capatazId);
        String tokenObrero = token("obrero.e@smartvolt.cl", "obrero123");

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenObrero))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenObrero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Otro Obrero",
                                  "correo": "obrero.f@smartvolt.cl",
                                  "clave": "obrero123",
                                  "rol": "OBRERO",
                                  "capatazId": "%s"
                                }
                                """.formatted(capatazId)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/usuarios/" + capatazId)
                        .header("Authorization", "Bearer " + tokenObrero))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer token-inventado"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void correoDuplicadoResponde409() throws Exception {
        String token = tokenAdmin();
        crearCapataz(token, "capataz.dup@smartvolt.cl", "capataz123");

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Carlos Repetido",
                                  "correo": "capataz.dup@smartvolt.cl",
                                  "clave": "capataz123",
                                  "rol": "CAPATAZ",
                                  "capatazId": null
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("El correo ya esta registrado"));
    }

    @Test
    void bajaLogicaDesactivaYBloqueaElLogin() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.f@smartvolt.cl", "capataz123");
        String obreroId = crearObrero(token, "obrero.baja@smartvolt.cl", "obrero123", capatazId);

        mockMvc.perform(delete("/api/usuarios/" + obreroId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(obreroId))
                .andExpect(jsonPath("$.activo").value(false));

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .param("rol", "OBRERO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].activo").value(false));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "obrero.baja@smartvolt.cl", "clave": "obrero123"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/usuarios/" + obreroId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    void tokenDeUsuarioDesactivadoResponde401() throws Exception {
        String tokenAdmin = tokenAdmin();
        String capatazId = crearCapataz(tokenAdmin, "capataz.h@smartvolt.cl", "capataz123");
        String obreroId = crearObrero(tokenAdmin, "obrero.token@smartvolt.cl", "obrero123", capatazId);
        String tokenObrero = token("obrero.token@smartvolt.cl", "obrero123");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenObrero))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/usuarios/" + obreroId)
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenObrero))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jsonDeUsuarioTieneExactamenteLasClavesDelContrato() throws Exception {
        String cuerpo = mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenAdmin()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode usuario = json.readTree(cuerpo);
        Set<String> campos = new HashSet<>();
        usuario.fieldNames().forEachRemaining(campos::add);

        assertEquals(
                Set.of("id", "nombre", "correo", "rol", "faenaId", "capatazId", "activo"),
                campos
        );
        assertFalse(campos.contains("claveHash"));
        assertFalse(campos.contains("clave"));
    }

    @Test
    void validacionesRechazanDatosInvalidos() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.g@smartvolt.cl", "capataz123");

        crearInvalido(token, """
                {"nombre": "Jo", "correo": "corto@smartvolt.cl", "clave": "clave123",
                 "rol": "OBRERO", "capatazId": "%s"}
                """.formatted(capatazId));

        crearInvalido(token, """
                {"nombre": "Clave Corta", "correo": "clavecorta@smartvolt.cl", "clave": "123",
                 "rol": "OBRERO", "capatazId": "%s"}
                """.formatted(capatazId));

        crearInvalido(token, """
                {"nombre": "Rol Admin", "correo": "roladmin@smartvolt.cl", "clave": "clave123",
                 "rol": "ADMIN", "capatazId": null}
                """);

        crearInvalido(token, """
                {"nombre": "Capataz Malo", "correo": "capatazm@smartvolt.cl", "clave": "clave123",
                 "rol": "CAPATAZ", "capatazId": "%s"}
                """.formatted(capatazId));

        crearInvalido(token, """
                {"nombre": "Obrero Sin Jefe", "correo": "sinjefe@smartvolt.cl", "clave": "clave123",
                 "rol": "OBRERO", "capatazId": null}
                """);

        crearInvalido(token, """
                {"nombre": "Obrero Mal Jefe", "correo": "maljefe@smartvolt.cl", "clave": "clave123",
                 "rol": "OBRERO", "capatazId": "NO-EXISTE"}
                """);

        crearInvalido(token, """
                {"nombre": "Correo Malo", "correo": "sin-arroba", "clave": "clave123",
                 "rol": "OBRERO", "capatazId": "%s"}
                """.formatted(capatazId));
    }

    @Test
    void logoutInvalidaElToken() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void actualizarUsuarioCambiaDatosYClave() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.act@smartvolt.cl", "capataz123");

        mockMvc.perform(put("/api/usuarios/" + capatazId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Capataz Actualizado",
                                  "correo": "capataz.act@smartvolt.cl",
                                  "rol": "CAPATAZ",
                                  "capatazId": null,
                                  "activo": true,
                                  "clave": "nueva1234"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Capataz Actualizado"))
                .andExpect(jsonPath("$.rol").value("CAPATAZ"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.claveHash").doesNotExist());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "capataz.act@smartvolt.cl", "clave": "nueva1234"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "capataz.act@smartvolt.cl", "clave": "capataz123"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ultimoAdminNoSePuedeDesactivarNiCambiarDeRol() throws Exception {
        String token = tokenAdmin();
        String mensaje = "No se puede desactivar ni cambiar el rol del ultimo administrador activo";

        mockMvc.perform(delete("/api/usuarios/ADM-001")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(mensaje));

        mockMvc.perform(put("/api/usuarios/ADM-001")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rol": "SUPERVISOR"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(mensaje));

        mockMvc.perform(put("/api/usuarios/ADM-001")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activo": false}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(mensaje));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ADMIN"))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void obreroNoSeAsignaACapatazInactivo() throws Exception {
        String token = tokenAdmin();

        String capatazInactivo = crearCapataz(
                token, "capataz.inactivo@smartvolt.cl", "capataz123");
        mockMvc.perform(delete("/api/usuarios/" + capatazInactivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        crearInvalido(token, """
                {"nombre": "Obrero Con Jefe Inactivo",
                 "correo": "obrero.jefe.inactivo@smartvolt.cl", "clave": "obrero123",
                 "rol": "OBRERO", "capatazId": "%s"}
                """.formatted(capatazInactivo));

        String capatazActivo = crearCapataz(
                token, "capataz.activo@smartvolt.cl", "capataz123");
        String obreroId = crearObrero(
                token, "obrero.cambio.jefe@smartvolt.cl", "obrero123", capatazActivo);
        mockMvc.perform(delete("/api/usuarios/" + capatazActivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/usuarios/" + obreroId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capatazId": "%s"}
                                """.formatted(capatazActivo)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El capataz indicado no esta activo"));
    }

    private String tokenAdmin() throws Exception {
        return token(ADMIN_CORREO, ADMIN_CLAVE);
    }

    private String token(String correo, String clave) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "%s", "clave": "%s"}
                                """.formatted(correo, clave)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(cuerpo).get("token").asText();
    }

    private String crearCapataz(String token, String correo, String clave) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Capataz de Prueba",
                                  "correo": "%s",
                                  "clave": "%s",
                                  "rol": "CAPATAZ",
                                  "capatazId": null
                                }
                                """.formatted(correo, clave)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(cuerpo).get("id").asText();
    }

    private String crearObrero(String token, String correo, String clave, String capatazId)
            throws Exception {
        String cuerpo = mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Obrero de Prueba",
                                  "correo": "%s",
                                  "clave": "%s",
                                  "rol": "OBRERO",
                                  "capatazId": "%s"
                                }
                                """.formatted(correo, clave, capatazId)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(cuerpo).get("id").asText();
    }

    private void crearInvalido(String token, String cuerpo) throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    private static Path crearBaseTemporal() {
        try {
            return Files.createTempFile("smartvolt-usuarios-test-", ".db");
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo crear la base temporal", ex);
        }
    }
}
