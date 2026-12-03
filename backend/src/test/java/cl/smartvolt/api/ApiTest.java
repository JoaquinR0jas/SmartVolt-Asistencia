package cl.smartvolt.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
    private static final String ADMIN_CORREO = "joaq.rojasl@duocuc.cl";
    private static final String ADMIN_CLAVE = "admin1234";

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
        jdbc.update("DELETE FROM usuarios WHERE correo <> ?", ADMIN_CORREO);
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
    void faenaGetExigeTokenYDevuelveLaFaenaSembrada() throws Exception {
        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + tokenAdmin()))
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

        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token))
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
    void faenaPutRechazaCamposFaltantesOInvalidos() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sin Coordenadas",
                                  "address": "Ruta 5 km 20",
                                  "radiusMeters": 450,
                                  "perimeterVersion": 2,
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La latitud y la longitud son obligatorias"));

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Coordenada Cero",
                                  "address": "Ruta 5 km 20",
                                  "latitude": 0,
                                  "longitude": -70.60,
                                  "radiusMeters": 450,
                                  "perimeterVersion": 2,
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La latitud y la longitud no pueden ser 0"));

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Radio Cero",
                                  "address": "Ruta 5 km 20",
                                  "latitude": -33.40,
                                  "longitude": -70.60,
                                  "radiusMeters": 0,
                                  "perimeterVersion": 2,
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El radio debe ser mayor que cero"));

        mockMvc.perform(put("/api/faenas/FAENA-DEMO-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sin Estado",
                                  "address": "Ruta 5 km 20",
                                  "latitude": -33.40,
                                  "longitude": -70.60,
                                  "radiusMeters": 450,
                                  "perimeterVersion": 2
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El estado active es obligatorio"));
    }

    @Test
    void asistenciaPostTomaWorkerYSiteDelToken() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-TEST-01",
                                  "workerId": "OP-001",
                                  "siteId": "FAENA-OTRA",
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
                .andExpect(jsonPath("$.workerId").value("ADM-001"))
                .andExpect(jsonPath("$.siteId").value("FAENA-DEMO-01"))
                .andExpect(jsonPath("$.mockSignal").value(false));

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-TEST-02",
                                  "workerId": "OP-001",
                                  "siteId": "FAENA-OTRA",
                                  "timestampMillis": 1793651400000,
                                  "type": "CHECK_OUT",
                                  "mockSignal": true,
                                  "syncState": "PENDING"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.workerId").value("ADM-001"))
                .andExpect(jsonPath("$.siteId").value("FAENA-DEMO-01"));

        mockMvc.perform(get("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .param("siteId", "FAENA-DEMO-01")
                        .param("workerId", "ADM-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value("A-TEST-02"))
                .andExpect(jsonPath("$[1].id").value("A-TEST-01"));
    }

    @Test
    void asistenciaValidaTipoYUbicacion() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-MAL-01",
                                  "timestampMillis": 1793617200000,
                                  "type": "OTRO",
                                  "syncState": "SYNCED"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El tipo de marca debe ser CHECK_IN o CHECK_OUT"));

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-MAL-02",
                                  "timestampMillis": 1793617200000,
                                  "type": "CHECK_IN",
                                  "latitude": 999,
                                  "longitude": -70.52,
                                  "syncState": "SYNCED"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La latitud debe estar entre -90 y 90"));

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-MAL-03",
                                  "timestampMillis": 1793617200000,
                                  "type": "CHECK_IN",
                                  "latitude": -33.35,
                                  "syncState": "SYNCED"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("La latitud y la longitud deben venir juntas"));
    }

    @Test
    void asistenciaGetRespetaLosRoles() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.asis@smartvolt.cl", "capataz123");
        String obreroId = crearObrero(
                token, "obrero.asis@smartvolt.cl", "obrero123", capatazId);
        crearSupervisor(token, "supervisor.asis@smartvolt.cl", "super123");

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer "
                                + token("obrero.asis@smartvolt.cl", "obrero123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "A-PROPIA",
                                  "workerId": "ADM-001",
                                  "siteId": "FAENA-OTRA",
                                  "timestampMillis": 200,
                                  "type": "CHECK_IN",
                                  "syncState": "SYNCED"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.workerId").value(obreroId))
                .andExpect(jsonPath("$.siteId").value("FAENA-DEMO-01"));

        jdbc.update("""
                INSERT INTO asistencias
                    (id, workerId, siteId, timestampMillis, type, mockSignal, syncState)
                VALUES ('A-OTRA', 'OTRO-WORKER', 'FAENA-OTRA', 300, 'CHECK_IN', 0, 'SYNCED')
                """);

        // El obrero pide las marcas de otro worker, pero solo recibe las suyas.
        mockMvc.perform(get("/api/asistencias")
                        .header("Authorization", "Bearer "
                                + token("obrero.asis@smartvolt.cl", "obrero123"))
                        .param("workerId", "ADM-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("A-PROPIA"))
                .andExpect(jsonPath("$[0].workerId").value(obreroId));

        // El capataz pide otra faena, pero solo ve la suya.
        mockMvc.perform(get("/api/asistencias")
                        .header("Authorization", "Bearer "
                                + token("capataz.asis@smartvolt.cl", "capataz123"))
                        .param("siteId", "FAENA-OTRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("A-PROPIA"))
                .andExpect(jsonPath("$[0].siteId").value("FAENA-DEMO-01"));

        // ADMIN y SUPERVISOR pueden consultar cualquier faena.
        mockMvc.perform(get("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .param("siteId", "FAENA-OTRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("A-OTRA"));

        mockMvc.perform(get("/api/asistencias")
                        .header("Authorization", "Bearer "
                                + token("supervisor.asis@smartvolt.cl", "super123"))
                        .param("siteId", "FAENA-OTRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("A-OTRA"));
    }

    @Test
    void asistenciaDuplicadaResponde409() throws Exception {
        String token = tokenAdmin();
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
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("La asistencia ya existe"));
    }

    @Test
    void solicitudPostSoloObreroYConDatosDelToken() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-ADMIN-01", "APROBADA")))
                .andExpect(status().isForbidden());

        String capatazId = crearCapataz(token, "capataz.sol@smartvolt.cl", "capataz123");
        String obreroId = crearObrero(
                token, "obrero.sol@smartvolt.cl", "obrero123", capatazId);

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("capataz.sol@smartvolt.cl", "capataz123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-CAPATAZ-01", "PENDIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("obrero.sol@smartvolt.cl", "obrero123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-TEST-01", "APROBADA")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvalId").value("OT-TEST-01"))
                .andExpect(jsonPath("$.workerId").value(obreroId))
                .andExpect(jsonPath("$.siteId").value("FAENA-DEMO-01"))
                .andExpect(jsonPath("$.status").value("PENDIENTE"))
                .andExpect(jsonPath("$.approverId").value(""))
                .andExpect(jsonPath("$.approverRole").value("ADMIN"));

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("obrero.sol@smartvolt.cl", "obrero123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-TEST-01", "PENDIENTE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("La solicitud ya existe"));
    }

    @Test
    void solicitudPatchSoloAdminYPendiente() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.patch@smartvolt.cl", "capataz123");
        crearObrero(token, "obrero.patch@smartvolt.cl", "obrero123", capatazId);
        String tokenObrero = token("obrero.patch@smartvolt.cl", "obrero123");

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer " + tokenObrero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-PATCH-01", "PENDIENTE")))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/solicitudes/OT-PATCH-01")
                        .header("Authorization", "Bearer " + tokenObrero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "APROBADA", "decisionNote": "Propia"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/solicitudes/OT-PATCH-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "APROBADA",
                                  "approverId": "ADM-003",
                                  "approverRole": "SUPERVISOR",
                                  "decisionNote": "Aprobada"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROBADA"))
                .andExpect(jsonPath("$.approverId").value("ADM-001"))
                .andExpect(jsonPath("$.approverRole").value("ADMIN"))
                .andExpect(jsonPath("$.decisionNote").value("Aprobada"));

        // Una solicitud ya decidida no se puede volver a decidir.
        mockMvc.perform(patch("/api/solicitudes/OT-PATCH-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "RECHAZADA"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("La solicitud ya fue decidida"));

        // El administrador no puede aprobar una solicitud creada a su nombre.
        jdbc.update("""
                INSERT INTO solicitudes_horas_extra
                    (approvalId, workerId, siteId, dateMillis, authorizedStartMillis,
                     authorizedEndMillis, approverRole, approverId, status, reason,
                     decisionNote, createdAtMillis)
                VALUES ('OT-ADMIN-PROPIA', 'ADM-001', 'FAENA-DEMO-01', 1, 2, 3,
                        'ADMIN', '', 'PENDIENTE', 'Prueba', NULL, 4)
                """);

        mockMvc.perform(patch("/api/solicitudes/OT-ADMIN-PROPIA")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "APROBADA"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("No puede decidir su propia solicitud"));
    }

    @Test
    void solicitudSoloAceptaAprobarORechazar() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.estado@smartvolt.cl", "capataz123");
        crearObrero(token, "obrero.estado@smartvolt.cl", "obrero123", capatazId);

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("obrero.estado@smartvolt.cl", "obrero123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-ESTADO-01", "PENDIENTE")))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/solicitudes/OT-ESTADO-01")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CANCELADA"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("La solicitud solo se puede aprobar o rechazar"));
    }

    @Test
    void solicitudGetRespetaLosRoles() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.lista@smartvolt.cl", "capataz123");
        crearObrero(token, "obrero.lista@smartvolt.cl", "obrero123", capatazId);
        crearSupervisor(token, "supervisor.lista@smartvolt.cl", "super123");

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("obrero.lista@smartvolt.cl", "obrero123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-PROPIA", "PENDIENTE")))
                .andExpect(status().isCreated());

        jdbc.update("""
                INSERT INTO solicitudes_horas_extra
                    (approvalId, workerId, siteId, dateMillis, authorizedStartMillis,
                     authorizedEndMillis, approverRole, approverId, status, reason,
                     decisionNote, createdAtMillis)
                VALUES ('OT-OTRA', 'OTRO-WORKER', 'FAENA-OTRA', 1, 2, 3,
                        'ADMIN', '', 'PENDIENTE', 'Prueba', NULL, 4)
                """);

        mockMvc.perform(get("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("obrero.lista@smartvolt.cl", "obrero123"))
                        .param("workerId", "OTRO-WORKER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].approvalId").value("OT-PROPIA"));

        mockMvc.perform(get("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("capataz.lista@smartvolt.cl", "capataz123"))
                        .param("siteId", "FAENA-OTRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].approvalId").value("OT-PROPIA"))
                .andExpect(jsonPath("$[0].siteId").value("FAENA-DEMO-01"));

        mockMvc.perform(get("/api/solicitudes")
                        .header("Authorization", "Bearer " + token)
                        .param("siteId", "FAENA-OTRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].approvalId").value("OT-OTRA"));

        mockMvc.perform(get("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("supervisor.lista@smartvolt.cl", "super123"))
                        .param("siteId", "FAENA-OTRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].approvalId").value("OT-OTRA"));
    }

    @Test
    void solicitudConFechasInvalidasResponde400() throws Exception {
        String token = tokenAdmin();
        String capatazId = crearCapataz(token, "capataz.fecha@smartvolt.cl", "capataz123");
        crearObrero(token, "obrero.fecha@smartvolt.cl", "obrero123", capatazId);

        mockMvc.perform(post("/api/solicitudes")
                        .header("Authorization", "Bearer "
                                + token("obrero.fecha@smartvolt.cl", "obrero123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "approvalId": "OT-FECHA-01",
                                  "dateMillis": 1793847600000,
                                  "authorizedStartMillis": 1793919600000,
                                  "authorizedEndMillis": 1793912400000,
                                  "reason": "Fecha mala",
                                  "createdAtMillis": 1793920200000
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El fin autorizado debe ser posterior al inicio"));
    }

    @Test
    void sinTokenLasRutasCerradasResponden401() throws Exception {
        mockMvc.perform(get("/api/asistencias"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/asistencias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": \"A-401\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/solicitudes"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(solicitudJson("OT-401", "PENDIENTE")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/faenas/FAENA-DEMO-01"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void erroresDeProtocoloRespondenSuCodigo() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(get("/api/faenas/NO-EXISTE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("La faena no existe"));

        mockMvc.perform(patch("/api/solicitudes/NO-EXISTE")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "APROBADA"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("La solicitud no existe"));

        mockMvc.perform(get("/api/ruta-inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("La ruta no existe"));

        mockMvc.perform(delete("/api/health"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error").value("Metodo no permitido"));

        mockMvc.perform(post("/api/asistencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("texto"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error").value("Tipo de contenido no soportado"));
    }

    private String solicitudJson(String approvalId, String status) {
        return """
                {
                  "approvalId": "%s",
                  "workerId": "OP-001",
                  "siteId": "FAENA-OTRA",
                  "dateMillis": 1793847600000,
                  "authorizedStartMillis": 1793912400000,
                  "authorizedEndMillis": 1793919600000,
                  "approverRole": "SUPERVISOR",
                  "approverId": "ADM-003",
                  "status": "%s",
                  "reason": "Apoyo en cierre de turno",
                  "decisionNote": null,
                  "createdAtMillis": 1793920200000
                }
                """.formatted(approvalId, status);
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

    private String crearSupervisor(String token, String correo, String clave) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Supervisor de Prueba",
                                  "correo": "%s",
                                  "clave": "%s",
                                  "rol": "SUPERVISOR",
                                  "capatazId": null
                                }
                                """.formatted(correo, clave)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(cuerpo).get("id").asText();
    }

    private static Path crearBaseTemporal() {
        try {
            return Files.createTempFile("smartvolt-api-test-", ".db");
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo crear la base temporal", ex);
        }
    }
}
