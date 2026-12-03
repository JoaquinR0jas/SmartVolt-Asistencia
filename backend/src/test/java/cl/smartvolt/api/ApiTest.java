package cl.smartvolt.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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
 * Pruebas de integracion de la API con una base SQLite temporal.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiTest {

    private static final Path BASE_TEMPORAL = crearBaseTemporal();

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("smartvolt.db-path", BASE_TEMPORAL::toString);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper json;

    @BeforeEach
    void limpiarBase() {
        jdbc.update("DELETE FROM asistencias");
        jdbc.update("DELETE FROM solicitudes_horas_extra");
        jdbc.update("DELETE FROM faenas");
        jdbc.update("""
                INSERT INTO faenas
                    (siteId, name, address, latitude, longitude, radiusMeters,
                     perimeterVersion, active)
                VALUES ('FAENA-DEMO-01', 'Faena Andes',
                        'Camino a Farellones km 12, Lo Barnechea',
                        -33.35, -70.52, 300, 1, 1)
                """);
    }

    @Test
    void healthRespondeOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void faenaGetDevuelveLaFaenaSembrada() throws Exception {
        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteId").value("FAENA-DEMO-01"))
                .andExpect(jsonPath("$.name").value("Faena Andes"))
                .andExpect(jsonPath("$.radiusMeters").value(300))
                .andExpect(jsonPath("$.perimeterVersion").value(1))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void faenaPutGuardaEIncrementaVersion() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "siteId": "FAENA-DEMO-01",
                                  "name": "Faena Andes Norte",
                                  "address": "Ruta 5 km 20",
                                  "latitude": -33.40,
                                  "longitude": -70.60,
                                  "radiusMeters": 450,
                                  "perimeterVersion": 2,
                                  "active": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Faena Andes Norte"))
                .andExpect(jsonPath("$.radiusMeters").value(450))
                .andExpect(jsonPath("$.perimeterVersion").value(2));

        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Faena Andes Norte"))
                .andExpect(jsonPath("$.perimeterVersion").value(2));

        // Una version menor no debe hacer retroceder el perimetro.
        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "siteId": "FAENA-DEMO-01",
                                  "name": "Faena Andes Norte",
                                  "address": "Ruta 5 km 20",
                                  "latitude": -33.40,
                                  "longitude": -70.60,
                                  "radiusMeters": 450,
                                  "perimeterVersion": 1,
                                  "active": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perimeterVersion").value(2));
    }

    @Test
    void asistenciaPostYGetConFiltroYOrden() throws Exception {
        mockMvc.perform(post("/api/asistencias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-TEST-01",
                                  "workerId": "OP-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "timestampMillis": 1793617200000,
                                  "type": "CHECK_IN",
                                  "latitude": -33.35,
                                  "longitude": -70.52,
                                  "accuracyMeters": 5.0,
                                  "beaconId": "BEACON-01",
                                  "rssi": -60,
                                  "mockSignal": false,
                                  "syncState": "SYNCED"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("A-TEST-01"))
                .andExpect(jsonPath("$.mockSignal").value(false));

        mockMvc.perform(post("/api/asistencias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-TEST-02",
                                  "workerId": "OP-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "timestampMillis": 1793651400000,
                                  "type": "CHECK_OUT",
                                  "mockSignal": true,
                                  "syncState": "PENDING"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/asistencias")
                        .param("siteId", "FAENA-DEMO-01")
                        .param("workerId", "OP-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value("A-TEST-02"))
                .andExpect(jsonPath("$[1].id").value("A-TEST-01"));
    }

    @Test
    void asistenciaDuplicadaResponde409() throws Exception {
        String cuerpo = """
                {
                  "id": "A-DUP-01",
                  "workerId": "OP-001",
                  "siteId": "FAENA-DEMO-01",
                  "timestampMillis": 1793617200000,
                  "type": "CHECK_IN",
                  "mockSignal": false,
                  "syncState": "SYNCED"
                }
                """;

        mockMvc.perform(post("/api/asistencias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/asistencias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("La asistencia ya existe"));
    }

    @Test
    void solicitudPostPatchYGet() throws Exception {
        mockMvc.perform(post("/api/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "approvalId": "OT-TEST-01",
                                  "workerId": "OP-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "dateMillis": 1793847600000,
                                  "authorizedStartMillis": 1793912400000,
                                  "authorizedEndMillis": 1793919600000,
                                  "approverRole": "ADMIN",
                                  "approverId": "",
                                  "status": "PENDIENTE",
                                  "reason": "Apoyo en cierre de turno",
                                  "decisionNote": null,
                                  "createdAtMillis": 1793920200000
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvalId").value("OT-TEST-01"))
                .andExpect(jsonPath("$.status").value("PENDIENTE"));

        mockMvc.perform(patch("/api/solicitudes/OT-TEST-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "APROBADA",
                                  "approverId": "ADM-003",
                                  "decisionNote": "Aprobada"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROBADA"))
                .andExpect(jsonPath("$.approverId").value("ADM-003"))
                .andExpect(jsonPath("$.decisionNote").value("Aprobada"))
                .andExpect(jsonPath("$.approverRole").value("ADMIN"));

        mockMvc.perform(get("/api/solicitudes")
                        .param("siteId", "FAENA-DEMO-01")
                        .param("workerId", "OP-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("APROBADA"));
    }

    @Test
    void solicitudConEstadoInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/api/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "approvalId": "OT-MAL-01",
                                  "workerId": "OP-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "dateMillis": 1793847600000,
                                  "authorizedStartMillis": 1793912400000,
                                  "authorizedEndMillis": 1793919600000,
                                  "approverRole": "ADMIN",
                                  "approverId": "",
                                  "status": "OTRO",
                                  "reason": "Prueba",
                                  "createdAtMillis": 1793920200000
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Estado de solicitud no permitido"));
    }

    @Test
    void recursosInexistentesResponden404() throws Exception {
        mockMvc.perform(get("/api/faenas/NO-EXISTE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("La faena no existe"));

        mockMvc.perform(patch("/api/solicitudes/NO-EXISTE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "APROBADA",
                                  "approverId": "ADM-003",
                                  "decisionNote": "Aprobada"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("La solicitud no existe"));
    }

    private String tokenAdmin() throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo": "joaq.rojasl@duocuc.cl", "clave": "admin1234"}
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(cuerpo).get("token").asText();
    }

    private static Path crearBaseTemporal() {
        try {
            return Files.createTempFile("smartvolt-api-test-", ".db");
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo crear la base temporal", ex);
        }
    }
}
