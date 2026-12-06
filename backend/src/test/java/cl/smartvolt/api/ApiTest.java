package cl.smartvolt.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Assertions;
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
 * Pruebas de integracion del backend de sincronizacion con una base SQLite
 * temporal. No hay login ni token: todas las rutas son publicas.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiTest {

    private static final Path BASE_TEMPORAL = crearBaseTemporal();
    private static final String SITE = "FAENA-DEMO-01";

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("smartvolt.db-path", BASE_TEMPORAL::toString);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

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
    void saludRespondeOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void faenaGetDevuelveLaFaenaSembrada() throws Exception {
        mockMvc.perform(get("/api/faenas/" + SITE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteId").value(SITE))
                .andExpect(jsonPath("$.name").value("Faena Andes"))
                .andExpect(jsonPath("$.address")
                        .value("Camino a Farellones km 12, Lo Barnechea"))
                .andExpect(jsonPath("$.latitude").value(-33.35))
                .andExpect(jsonPath("$.longitude").value(-70.52))
                .andExpect(jsonPath("$.radiusMeters").value(300))
                .andExpect(jsonPath("$.perimeterVersion").value(1))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void loteDeMarcasSeGuardaCompleto() throws Exception {
        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteMarcas("A-001", "A-002")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(2));

        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteMarcas("A-003", "A-004")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(2));

        List<Map<String, Object>> filas = jdbc.queryForList(
                "SELECT id, workerId, siteId, type, mockSignal, syncState "
                        + "FROM asistencias ORDER BY id");
        Assertions.assertEquals(4, filas.size());
        Assertions.assertEquals("OBR-001", filas.get(0).get("workerId"));
        Assertions.assertEquals(SITE, filas.get(0).get("siteId"));
        Assertions.assertEquals("CHECK_IN", filas.get(0).get("type"));
        Assertions.assertEquals(0, filas.get(0).get("mockSignal"));
        Assertions.assertEquals("PENDIENTE", filas.get(0).get("syncState"));
    }

    @Test
    void loteDeMarcasEsIdempotente() throws Exception {
        String lote = loteMarcas("A-DUP-01");

        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lote))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lote))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM asistencias WHERE id = 'A-DUP-01'", Integer.class);
        Assertions.assertEquals(1, cantidad);
    }

    @Test
    void loteDeSolicitudesSeGuardaCompleto() throws Exception {
        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteSolicitudes("OT-001", "OT-002")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(2));

        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM solicitudes_horas_extra", Integer.class);
        Assertions.assertEquals(2, cantidad);

        // Reenviar el mismo lote tampoco duplica.
        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteSolicitudes("OT-001", "OT-002")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(2));

        cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM solicitudes_horas_extra", Integer.class);
        Assertions.assertEquals(2, cantidad);
    }

    @Test
    void faenaPutGuardaDevuelveYSeConsulta() throws Exception {
        mockMvc.perform(put("/api/sync/faena")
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
                .andExpect(jsonPath("$.siteId").value(SITE))
                .andExpect(jsonPath("$.name").value("Faena Andes Norte"))
                .andExpect(jsonPath("$.radiusMeters").value(450))
                .andExpect(jsonPath("$.perimeterVersion").value(2));

        mockMvc.perform(get("/api/faenas/" + SITE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Faena Andes Norte"))
                .andExpect(jsonPath("$.latitude").value(-33.40))
                .andExpect(jsonPath("$.perimeterVersion").value(2));
    }

    @Test
    void loteDeMarcasInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El id de la marca es obligatorio"));

        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"id\": \"NO-ES-ARRAY\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El cuerpo de la peticion no es valido"));
    }

    @Test
    void faenaInexistenteResponde404() throws Exception {
        mockMvc.perform(get("/api/faenas/FAENA-QUE-NO-EXISTE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("La faena no existe"));
    }

    private String loteMarcas(String... ids) {
        StringBuilder lote = new StringBuilder("[");
        for (int i = 0; i < ids.length; i++) {
            if (i > 0) {
                lote.append(',');
            }
            lote.append("""
                    {
                      "id": "%s",
                      "workerId": "OBR-001",
                      "siteId": "FAENA-DEMO-01",
                      "timestampMillis": 1793617200000,
                      "type": "CHECK_IN",
                      "latitude": -33.35,
                      "longitude": -70.52,
                      "accuracyMeters": 5.0,
                      "beaconId": "BEACON-01",
                      "rssi": -60,
                      "mockSignal": false,
                      "syncState": "PENDIENTE"
                    }
                    """.formatted(ids[i]));
        }
        return lote.append(']').toString();
    }

    private String loteSolicitudes(String... ids) {
        StringBuilder lote = new StringBuilder("[");
        for (int i = 0; i < ids.length; i++) {
            if (i > 0) {
                lote.append(',');
            }
            lote.append("""
                    {
                      "approvalId": "%s",
                      "workerId": "OBR-001",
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
                    """.formatted(ids[i]));
        }
        return lote.append(']').toString();
    }

    private static Path crearBaseTemporal() {
        try {
            return Files.createTempFile("smartvolt-api-test-", ".db");
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo crear la base temporal", ex);
        }
    }
}
