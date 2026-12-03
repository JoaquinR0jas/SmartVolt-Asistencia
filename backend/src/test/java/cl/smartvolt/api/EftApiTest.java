package cl.smartvolt.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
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
 * Pruebas del alcance EFT: registro publico, recuperacion de clave, perfil,
 * rol SUPERVISOR de solo lectura, permisos 403 y diagnostico de la base.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EftApiTest {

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
    void registroCreaObreroYDevuelveToken() throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Ana Registro",
                                  "correo": "ana.registro@smartvolt.cl",
                                  "clave": "clave123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.usuario.id").isNotEmpty())
                .andExpect(jsonPath("$.usuario.nombre").value("Ana Registro"))
                .andExpect(jsonPath("$.usuario.correo").value("ana.registro@smartvolt.cl"))
                .andExpect(jsonPath("$.usuario.rol").value("OBRERO"))
                .andExpect(jsonPath("$.usuario.faenaId").value("FAENA-DEMO-01"))
                .andExpect(jsonPath("$.usuario.capatazId").doesNotExist())
                .andExpect(jsonPath("$.usuario.activo").value(true))
                .andExpect(jsonPath("$.usuario.claveHash").doesNotExist())
                .andExpect(jsonPath("$.usuario.clave").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = json.readTree(cuerpo).get("token").asText();
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("ana.registro@smartvolt.cl"))
                .andExpect(jsonPath("$.rol").value("OBRERO"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "ana.registro@smartvolt.cl", "clave": "clave123"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void registroConCorreoDuplicadoResponde409() throws Exception {
        registrar("duplicado@smartvolt.cl", "clave123");

        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Otro Nombre",
                                  "correo": "DUPLICADO@SMARTVOLT.CL",
                                  "clave": "otraclave"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("El correo ya esta registrado"));
    }

    @Test
    void registroValidaNombreCorreoYClave() throws Exception {
        registroInvalido("""
                {"nombre": "Jo", "correo": "corto@smartvolt.cl", "clave": "clave123"}
                """);
        registroInvalido("""
                {"nombre": "Correo Malo", "correo": "sin-arroba", "clave": "clave123"}
                """);
        registroInvalido("""
                {"nombre": "Clave Corta", "correo": "clavecorta@smartvolt.cl", "clave": "123"}
                """);
        registroInvalido("""
                {"nombre": "", "correo": "sinnombre@smartvolt.cl", "clave": "clave123"}
                """);
    }

    @Test
    void recuperarGeneraClaveTemporalYPermiteLogin() throws Exception {
        registrar("recuperar@smartvolt.cl", "claveVieja1");

        String cuerpo = mockMvc.perform(post("/api/auth/recuperar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "recuperar@smartvolt.cl"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").isNotEmpty())
                .andExpect(jsonPath("$.claveTemporal").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String temporal = json.readTree(cuerpo).get("claveTemporal").asText();
        assertEquals(10, temporal.length());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "recuperar@smartvolt.cl", "clave": "claveVieja1"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "recuperar@smartvolt.cl", "clave": "%s"}
                                """.formatted(temporal)))
                .andExpect(status().isOk());
    }

    @Test
    void recuperarCorreoInexistenteNoRevelaLaCuenta() throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/recuperar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "nadie@smartvolt.cl"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").isNotEmpty())
                .andExpect(jsonPath("$.claveTemporal").value(""))
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode respuesta = json.readTree(cuerpo);
        assertFalse(respuesta.has("usuario"));
        assertFalse(respuesta.has("claveHash"));
        assertNotNull(respuesta.get("mensaje").asText());
    }

    @Test
    void perfilActualizaNombreCorreoYClave() throws Exception {
        String token = registrar("perfil@smartvolt.cl", "clave123");

        mockMvc.perform(put("/api/auth/perfil")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Perfil Actualizado",
                                  "correo": "perfil.nuevo@smartvolt.cl",
                                  "clave": "nueva1234"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.nombre").value("Perfil Actualizado"))
                .andExpect(jsonPath("$.correo").value("perfil.nuevo@smartvolt.cl"))
                .andExpect(jsonPath("$.rol").value("OBRERO"))
                .andExpect(jsonPath("$.faenaId").value("FAENA-DEMO-01"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.claveHash").doesNotExist());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "perfil@smartvolt.cl", "clave": "clave123"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "perfil.nuevo@smartvolt.cl", "clave": "nueva1234"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "perfil.nuevo@smartvolt.cl", "clave": "clave123"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void perfilSinClaveConservaLaClaveActual() throws Exception {
        String token = registrar("perfil.sinclave@smartvolt.cl", "clave123");

        mockMvc.perform(put("/api/auth/perfil")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Solo Cambio Nombre",
                                  "correo": "perfil.sinclave@smartvolt.cl"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Solo Cambio Nombre"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "perfil.sinclave@smartvolt.cl", "clave": "clave123"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void perfilConCorreoDeOtroUsuarioResponde409() throws Exception {
        String token = registrar("perfil.a@smartvolt.cl", "clave123");
        registrar("perfil.b@smartvolt.cl", "clave123");

        mockMvc.perform(put("/api/auth/perfil")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Perfil A",
                                  "correo": "perfil.b@smartvolt.cl"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("El correo ya esta registrado"));
    }

    @Test
    void supervisorPuedeLeerUsuariosYCuadrillaPeroNoEscribir() throws Exception {
        String tokenAdmin = tokenAdmin();
        String capatazId = crearCapataz(tokenAdmin, "capataz.sup@smartvolt.cl", "capataz123");
        String obreroId = crearObrero(
                tokenAdmin, "obrero.sup@smartvolt.cl", "obrero123", capatazId);

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Sofia Supervisora",
                                  "correo": "supervisor@smartvolt.cl",
                                  "clave": "super123",
                                  "rol": "SUPERVISOR",
                                  "capatazId": null
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("SUPERVISOR"))
                .andExpect(jsonPath("$.capatazId").doesNotExist())
                .andExpect(jsonPath("$.claveHash").doesNotExist());

        String tokenSupervisor = token("supervisor@smartvolt.cl", "super123");

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenSupervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[?(@.rol == 'SUPERVISOR')]").exists());

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenSupervisor)
                        .param("rol", "OBRERO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].correo").value("obrero.sup@smartvolt.cl"));

        mockMvc.perform(get("/api/usuarios/cuadrilla/" + capatazId)
                        .header("Authorization", "Bearer " + tokenSupervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(obreroId));

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenSupervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "No Permitido",
                                  "correo": "no.permitido@smartvolt.cl",
                                  "clave": "clave123",
                                  "rol": "OBRERO",
                                  "capatazId": "%s"
                                }
                                """.formatted(capatazId)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/usuarios/" + obreroId)
                        .header("Authorization", "Bearer " + tokenSupervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Editado por Supervisor"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/usuarios/" + obreroId)
                        .header("Authorization", "Bearer " + tokenSupervisor))
                .andExpect(status().isForbidden());

        // Ni el CAPATAZ ni el OBRERO pueden listar todos los usuarios.
        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token(
                                "capataz.sup@smartvolt.cl", "capataz123")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token(
                                "obrero.sup@smartvolt.cl", "obrero123")))
                .andExpect(status().isForbidden());
    }

    @Test
    void crearSupervisorConCapatazResponde400() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Supervisor Malo",
                                  "correo": "supervisor.malo@smartvolt.cl",
                                  "clave": "super123",
                                  "rol": "SUPERVISOR",
                                  "capatazId": "USR-INVENTADO"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Un supervisor no puede tener capataz"));
    }

    @Test
    void soloAdminPuedeEditarLaFaena() throws Exception {
        String cuerpo = """
                {
                  "siteId": "FAENA-DEMO-01",
                  "name": "Faena Editada por Admin",
                  "address": "Camino a Farellones km 12, Lo Barnechea",
                  "latitude": -33.35,
                  "longitude": -70.52,
                  "radiusMeters": 350,
                  "perimeterVersion": 2,
                  "active": true
                }
                """;

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnauthorized());

        String tokenObrero = registrar("faena.obrero@smartvolt.cl", "clave123");
        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + tokenObrero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden());

        String tokenAdmin = tokenAdmin();
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Supervisor Faena",
                                  "correo": "faena.supervisor@smartvolt.cl",
                                  "clave": "super123",
                                  "rol": "SUPERVISOR",
                                  "capatazId": null
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token(
                                "faena.supervisor@smartvolt.cl", "super123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Faena Editada por Admin"))
                .andExpect(jsonPath("$.radiusMeters").value(350));
    }

    @Test
    void recuperarAdminNoDevuelveClaveNiCambiaLaClave() throws Exception {
        String cuerpoAdmin = mockMvc.perform(post("/api/auth/recuperar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "%s"}
                                """.formatted(ADMIN_CORREO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").isNotEmpty())
                .andExpect(jsonPath("$.claveTemporal").value(""))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String cuerpoInexistente = mockMvc.perform(post("/api/auth/recuperar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "nadie@smartvolt.cl"}
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertEquals(
                json.readTree(cuerpoInexistente).get("mensaje").asText(),
                json.readTree(cuerpoAdmin).get("mensaje").asText());
        assertEquals("", json.readTree(cuerpoAdmin).get("claveTemporal").asText());

        // La clave del administrador de demo no se toca.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "%s", "clave": "%s"}
                                """.formatted(ADMIN_CORREO, ADMIN_CLAVE)))
                .andExpect(status().isOk());
    }

    @Test
    void faenaGetRequiereTokenYPermiteCualquierRol() throws Exception {
        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01"))
                .andExpect(status().isUnauthorized());

        String tokenObrero = registrar("faena.get@smartvolt.cl", "clave123");
        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + tokenObrero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteId").value("FAENA-DEMO-01"));
    }

    @Test
    void healthDbDevuelveRutaTablaYConteoSinClaves() throws Exception {
        mockMvc.perform(get("/api/health/db"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruta", containsString(".db")))
                .andExpect(jsonPath("$.tablaUsuarios").value(true))
                .andExpect(jsonPath("$.usuarios", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.clave").doesNotExist())
                .andExpect(jsonPath("$.claveHash").doesNotExist());
    }

    private void registroInvalido(String cuerpo) throws Exception {
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    private String registrar(String correo, String clave) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Usuario de Prueba",
                                  "correo": "%s",
                                  "clave": "%s"
                                }
                                """.formatted(correo, clave)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(cuerpo).get("token").asText();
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

    private static Path crearBaseTemporal() {
        try {
            return Files.createTempFile("smartvolt-eft-test-", ".db");
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo crear la base temporal", ex);
        }
    }
}
