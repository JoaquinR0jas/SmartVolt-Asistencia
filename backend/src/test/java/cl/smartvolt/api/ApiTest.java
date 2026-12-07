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
        jdbc.update("DELETE FROM intentos_asistencia");
        jdbc.update("DELETE FROM solicitudes_horas_extra");
        jdbc.update("DELETE FROM usuarios WHERE id LIKE 'TEST-%'");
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
    void faenaPutConVersionMenorResponde409YNoPisaLaActual() throws Exception {
        mockMvc.perform(put("/api/sync/faena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "siteId": "FAENA-DEMO-01",
                                  "name": "Faena Version Dos",
                                  "address": "Ruta 5 km 20",
                                  "latitude": -33.40,
                                  "longitude": -70.60,
                                  "radiusMeters": 450,
                                  "perimeterVersion": 2,
                                  "active": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/sync/faena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "siteId": "FAENA-DEMO-01",
                                  "name": "Faena Vieja",
                                  "address": "Direccion vieja",
                                  "latitude": -33.35,
                                  "longitude": -70.52,
                                  "radiusMeters": 300,
                                  "perimeterVersion": 1,
                                  "active": true
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value("La version del perimetro no puede ser menor a la actual"));

        mockMvc.perform(get("/api/faenas/" + SITE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Faena Version Dos"))
                .andExpect(jsonPath("$.radiusMeters").value(450))
                .andExpect(jsonPath("$.perimeterVersion").value(2));
    }

    @Test
    void faenaPutSinVersionResponde400() throws Exception {
        mockMvc.perform(put("/api/sync/faena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "siteId": "FAENA-DEMO-01",
                                  "name": "Sin version",
                                  "address": "Ruta 5 km 20",
                                  "latitude": -33.40,
                                  "longitude": -70.60,
                                  "radiusMeters": 450,
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("La version del perimetro debe ser mayor que cero"));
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

    @Test
    void usuariosSembradosSonVisiblesSinClaves() throws Exception {
        // El inicializador deja los tres perfiles demo al arrancar.
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ADM-001"))
                .andExpect(jsonPath("$[0].nombre").value("Joaquin Rojas"))
                .andExpect(jsonPath("$[0].correo").value("joaq.rojasl@duocuc.cl"))
                .andExpect(jsonPath("$[0].rol").value("ADMIN"))
                .andExpect(jsonPath("$[0].faenaId").value(SITE))
                .andExpect(jsonPath("$[0].activo").value(true))
                .andExpect(jsonPath("$[0].creadoMillis").isNumber())
                .andExpect(jsonPath("$[0].fechaCreacion").isNotEmpty())
                .andExpect(jsonPath("$[0].claveHash").doesNotExist())
                .andExpect(jsonPath("$[0].clave").doesNotExist())
                .andExpect(jsonPath("$[0].pin").doesNotExist());
    }

    @Test
    void usuariosSyncGuardaPerfilesSaneadosSinClaves() throws Exception {
        mockMvc.perform(post("/api/sync/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteUsuarios("TEST-U1", "TEST-U2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(2));

        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT nombre, correo, rol, faenaId, capatazId, activo, creadoMillis "
                        + "FROM usuarios WHERE id = 'TEST-U1'");
        Assertions.assertEquals("Ana Perez", fila.get("nombre"));
        Assertions.assertEquals("ana.perez@test.cl", fila.get("correo"));
        Assertions.assertEquals("OBRERO", fila.get("rol"));
        Assertions.assertEquals(SITE, fila.get("faenaId"));
        Assertions.assertEquals("CAP-001", fila.get("capatazId"));
        Assertions.assertEquals(1, fila.get("activo"));
        Assertions.assertEquals(1790000000000L, fila.get("creadoMillis"));

        // La tabla no tiene columnas para claves ni hashes, aunque el cliente
        // intente colarlas en el JSON.
        List<String> columnas = jdbc.query(
                "PRAGMA table_info(usuarios)",
                (rs, numero) -> rs.getString("name"));
        Assertions.assertFalse(columnas.contains("clave"));
        Assertions.assertFalse(columnas.contains("claveHash"));
        Assertions.assertFalse(columnas.contains("pin"));

        // El endpoint tampoco devuelve esos campos.
        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].claveHash").doesNotExist())
                .andExpect(jsonPath("$[0].clave").doesNotExist())
                .andExpect(jsonPath("$[0].pin").doesNotExist());
    }

    @Test
    void usuariosSyncEsIdempotenteYActualizaElPerfil() throws Exception {
        String primero = loteUsuarios("TEST-U3");
        mockMvc.perform(post("/api/sync/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(primero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        // El mismo id con el nombre cambiado no duplica: hace upsert.
        String actualizado = primero.replace("Ana Perez", "Ana Perez Actualizada");
        mockMvc.perform(post("/api/sync/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(actualizado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM usuarios WHERE id = 'TEST-U3'", Integer.class);
        Assertions.assertEquals(1, cantidad);
        String nombre = jdbc.queryForObject(
                "SELECT nombre FROM usuarios WHERE id = 'TEST-U3'", String.class);
        Assertions.assertEquals("Ana Perez Actualizada", nombre);
    }

    @Test
    void usuariosSyncInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/api/sync/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"id": "", "nombre": "Sin id", "correo": "x@test.cl",
                                  "rol": "OBRERO", "faenaId": "FAENA-DEMO-01",
                                  "activo": true, "creadoMillis": 1}]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El id del usuario es obligatorio"));

        mockMvc.perform(post("/api/sync/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"id": "TEST-MAL", "nombre": "Rol malo",
                                  "correo": "malo@test.cl", "rol": "JEFE",
                                  "faenaId": "FAENA-DEMO-01", "activo": true,
                                  "creadoMillis": 1}]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El rol del usuario no es valido"));
    }

    @Test
    void asistenciasGetIncluyeNombreYFecha() throws Exception {
        crearUsuarioPrueba("TEST-OP", "Operaria de Prueba");
        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteMarcasDe("A-VISTA-01", "TEST-OP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        mockMvc.perform(get("/api/asistencias").param("workerId", "TEST-OP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("A-VISTA-01"))
                .andExpect(jsonPath("$[0].workerId").value("TEST-OP"))
                .andExpect(jsonPath("$[0].workerNombre").value("Operaria de Prueba"))
                .andExpect(jsonPath("$[0].timestampMillis").value(1793617200000L))
                .andExpect(jsonPath("$[0].fecha").isNotEmpty())
                .andExpect(jsonPath("$[0].type").value("CHECK_IN"))
                .andExpect(jsonPath("$[0].claveHash").doesNotExist());
    }

    @Test
    void solicitudesGetIncluyeNombreYFechas() throws Exception {
        crearUsuarioPrueba("TEST-OP", "Operaria de Prueba");
        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteSolicitudesDe("OT-VISTA-01", "TEST-OP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        mockMvc.perform(get("/api/solicitudes").param("workerId", "TEST-OP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].approvalId").value("OT-VISTA-01"))
                .andExpect(jsonPath("$[0].workerNombre").value("Operaria de Prueba"))
                .andExpect(jsonPath("$[0].fecha").isNotEmpty())
                .andExpect(jsonPath("$[0].fechaInicio").isNotEmpty())
                .andExpect(jsonPath("$[0].fechaFin").isNotEmpty())
                .andExpect(jsonPath("$[0].status").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].approverNombre").value("Joaquin Rojas"));
    }

    @Test
    void loteDeIntentosSeGuardaYEsIdempotente() throws Exception {
        String lote = loteIntentos("I-001", "I-002");

        mockMvc.perform(post("/api/sync/intentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lote))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(2));

        // Reenviar el mismo lote no duplica filas.
        mockMvc.perform(post("/api/sync/intentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lote))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(2));

        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM intentos_asistencia", Integer.class);
        Assertions.assertEquals(2, cantidad);

        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT workerId, siteId, type, reason, accuracyMeters, beaconId, syncState "
                        + "FROM intentos_asistencia WHERE id = 'I-001'");
        Assertions.assertEquals("OBR-001", fila.get("workerId"));
        Assertions.assertEquals(SITE, fila.get("siteId"));
        Assertions.assertEquals("CHECK_IN", fila.get("type"));
        Assertions.assertEquals("Fuera de la geocerca", fila.get("reason"));
        Assertions.assertEquals(4.5, fila.get("accuracyMeters"));
        Assertions.assertEquals("BEACON-01", fila.get("beaconId"));
        Assertions.assertEquals("PENDIENTE", fila.get("syncState"));
    }

    @Test
    void intentosGetIncluyeNombreYFechaSinClaves() throws Exception {
        crearUsuarioPrueba("TEST-INT", "Operaria de Intentos");
        mockMvc.perform(post("/api/sync/intentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteIntentosDe("I-VISTA-01", "TEST-INT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        mockMvc.perform(get("/api/intentos").param("workerId", "TEST-INT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("I-VISTA-01"))
                .andExpect(jsonPath("$[0].workerId").value("TEST-INT"))
                .andExpect(jsonPath("$[0].workerNombre").value("Operaria de Intentos"))
                .andExpect(jsonPath("$[0].siteId").value(SITE))
                .andExpect(jsonPath("$[0].timestampMillis").value(1793617200000L))
                .andExpect(jsonPath("$[0].fecha").isNotEmpty())
                .andExpect(jsonPath("$[0].type").value("CHECK_IN"))
                .andExpect(jsonPath("$[0].reason").value("Fuera de la geocerca"))
                .andExpect(jsonPath("$[0].latitude").value(-33.40))
                .andExpect(jsonPath("$[0].longitude").value(-70.60))
                .andExpect(jsonPath("$[0].accuracyMeters").value(4.5))
                .andExpect(jsonPath("$[0].beaconId").value("BEACON-01"))
                .andExpect(jsonPath("$[0].syncState").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].claveHash").doesNotExist())
                .andExpect(jsonPath("$[0].clave").doesNotExist())
                .andExpect(jsonPath("$[0].pin").doesNotExist());
    }

    @Test
    void intentoInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/api/sync/intentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"id": "I-MAL", "workerId": "OBR-001",
                                  "siteId": "FAENA-DEMO-01", "timestampMillis": 1793617200000,
                                  "type": "CHECK_IN", "reason": "",
                                  "syncState": "PENDIENTE"}]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El motivo del intento es obligatorio"));
    }

    @Test
    void solicitudAprobadaSeActualizaAlReenviar() throws Exception {
        crearUsuarioPrueba("TEST-OP", "Operaria de Prueba");
        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteSolicitudesDe("OT-DEC-01", "TEST-OP")))
                .andExpect(status().isOk());

        // La app reenvia la misma solicitud con la decision del administrador
        // y su syncState local. El backend debe actualizar, no ignorar.
        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "approvalId": "OT-DEC-01",
                                  "workerId": "TEST-OP",
                                  "siteId": "FAENA-DEMO-01",
                                  "dateMillis": 1793847600000,
                                  "authorizedStartMillis": 1793912400000,
                                  "authorizedEndMillis": 1793919600000,
                                  "approverRole": "ADMIN",
                                  "approverId": "ADM-001",
                                  "status": "APROBADA",
                                  "reason": "Apoyo en cierre de turno",
                                  "decisionNote": "Aprobada por el administrador",
                                  "createdAtMillis": 1793920200000,
                                  "syncState": "PENDIENTE"
                                }]
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));

        Map<String, Object> fila = jdbc.queryForMap(
                "SELECT status, approverId, decisionNote "
                        + "FROM solicitudes_horas_extra WHERE approvalId = 'OT-DEC-01'");
        Assertions.assertEquals("APROBADA", fila.get("status"));
        Assertions.assertEquals("ADM-001", fila.get("approverId"));
        Assertions.assertEquals("Aprobada por el administrador", fila.get("decisionNote"));

        mockMvc.perform(get("/api/solicitudes").param("workerId", "TEST-OP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("APROBADA"))
                .andExpect(jsonPath("$[0].approverNombre").value("Joaquin Rojas"))
                .andExpect(jsonPath("$[0].decisionNote")
                        .value("Aprobada por el administrador"));

        // Un reintento viejo con PENDIENTE no puede revertir una decision.
        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteSolicitudesDe("OT-DEC-01", "TEST-OP")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/solicitudes").param("workerId", "TEST-OP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("APROBADA"));
    }

    @Test
    void solicitudFechaCalendarioSeMuestraEnUtc() throws Exception {
        long fecha = java.time.Instant.parse("2026-11-05T00:00:00Z").toEpochMilli();
        long inicio = fecha + 12L * 60 * 60 * 1000;
        long fin = inicio + 60L * 60 * 1000;

        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "approvalId": "OT-UTC-01",
                                  "workerId": "OBR-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "dateMillis": %d,
                                  "authorizedStartMillis": %d,
                                  "authorizedEndMillis": %d,
                                  "approverRole": "ADMIN",
                                  "approverId": "",
                                  "status": "PENDIENTE",
                                  "reason": "Turno de noche",
                                  "decisionNote": null,
                                  "createdAtMillis": %d,
                                  "syncState": "PENDIENTE"
                                }]
                                """.formatted(fecha, inicio, fin, fecha + 86_400_000L)))
                .andExpect(status().isOk());

        // dateMillis es un dia calendario en UTC; en Chile no debe retroceder
        // al 4 de noviembre.
        mockMvc.perform(get("/api/solicitudes").param("workerId", "OBR-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fecha").value("2026-11-05"))
                .andExpect(jsonPath("$[0].fechaInicio").isNotEmpty());
    }

    @Test
    void lotesVaciosResponden400() throws Exception {
        for (String ruta : List.of("usuarios", "marcas", "intentos", "solicitudes")) {
            mockMvc.perform(post("/api/sync/" + ruta)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("[]"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void idsRepetidosEnElMismoLoteResponden400() throws Exception {
        String marca = """
                {
                  "id": "A-REP",
                  "workerId": "OBR-001",
                  "siteId": "FAENA-DEMO-01",
                  "timestampMillis": 1793617200000,
                  "type": "CHECK_IN",
                  "syncState": "PENDIENTE"
                }
                """;
        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[" + marca + "," + marca + "]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El id de la marca esta repetido en el lote: A-REP"));
    }

    @Test
    void coordenadasInvalidasResponden400() throws Exception {
        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "id": "A-GPS-MAL",
                                  "workerId": "OBR-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "timestampMillis": 1793617200000,
                                  "type": "CHECK_IN",
                                  "latitude": 91.0,
                                  "longitude": -70.52,
                                  "syncState": "PENDIENTE"
                                }]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("La latitud de la marca no es valida"));

        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "id": "A-GPS-SOLA",
                                  "workerId": "OBR-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "timestampMillis": 1793617200000,
                                  "type": "CHECK_IN",
                                  "latitude": -33.35,
                                  "syncState": "PENDIENTE"
                                }]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("La marca debe enviar latitud y longitud juntas"));
    }

    @Test
    void tiposEstadosYFechasInvalidosResponden400() throws Exception {
        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "id": "A-TIPO-MAL",
                                  "workerId": "OBR-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "timestampMillis": 1793617200000,
                                  "type": "VISITA",
                                  "syncState": "PENDIENTE"
                                }]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El tipo de la marca no es valido"));

        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "approvalId": "OT-ESTADO-MAL",
                                  "workerId": "OBR-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "dateMillis": 1793847600000,
                                  "authorizedStartMillis": 1793912400000,
                                  "authorizedEndMillis": 1793919600000,
                                  "approverRole": "ADMIN",
                                  "approverId": "",
                                  "status": "DUDOSA",
                                  "reason": "x",
                                  "createdAtMillis": 1793920200000
                                }]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El estado de la solicitud no es valido"));

        mockMvc.perform(post("/api/sync/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "approvalId": "OT-FECHA-MAL",
                                  "workerId": "OBR-001",
                                  "siteId": "FAENA-DEMO-01",
                                  "dateMillis": 1793847600000,
                                  "authorizedStartMillis": 1793919600000,
                                  "authorizedEndMillis": 1793912400000,
                                  "approverRole": "ADMIN",
                                  "approverId": "",
                                  "status": "PENDIENTE",
                                  "reason": "x",
                                  "createdAtMillis": 1793920200000
                                }]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("La hora de termino debe ser mayor que la hora de inicio"));
    }

    @Test
    void limiteDeLasVistasFuncionaYValidaElParametro() throws Exception {
        mockMvc.perform(post("/api/sync/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loteMarcas("A-LIM-1", "A-LIM-2")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/asistencias").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/usuarios").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/asistencias").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("El limite debe estar entre 1 y 1000"));

        mockMvc.perform(get("/api/asistencias").param("limit", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("Un parametro de la peticion no es valido"));
    }

    private void crearUsuarioPrueba(String id, String nombre) throws Exception {
        mockMvc.perform(post("/api/sync/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "id": "%s",
                                  "nombre": "%s",
                                  "correo": "operaria@test.cl",
                                  "rol": "OBRERO",
                                  "faenaId": "FAENA-DEMO-01",
                                  "capatazId": "CAP-001",
                                  "activo": true,
                                  "creadoMillis": 1790000000000
                                }]
                                """.formatted(id, nombre)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidas").value(1));
    }

    private String loteUsuarios(String... ids) {
        StringBuilder lote = new StringBuilder("[");
        for (int i = 0; i < ids.length; i++) {
            if (i > 0) {
                lote.append(',');
            }
            lote.append("""
                    {
                      "id": "%s",
                      "nombre": "Ana Perez",
                      "correo": "ana.perez@test.cl",
                      "rol": "OBRERO",
                      "faenaId": "FAENA-DEMO-01",
                      "capatazId": "CAP-001",
                      "activo": true,
                      "creadoMillis": 1790000000000,
                      "claveHash": "NO-DEBE-GUARDARSE",
                      "clave": "NO-DEBE-GUARDARSE",
                      "pin": "1234"
                    }
                    """.formatted(ids[i]));
        }
        return lote.append(']').toString();
    }

    private String loteMarcasDe(String id, String workerId) {
        return """
                [{
                  "id": "%s",
                  "workerId": "%s",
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
                }]
                """.formatted(id, workerId);
    }

    private String loteSolicitudesDe(String id, String workerId) {
        return """
                [{
                  "approvalId": "%s",
                  "workerId": "%s",
                  "siteId": "FAENA-DEMO-01",
                  "dateMillis": 1793847600000,
                  "authorizedStartMillis": 1793912400000,
                  "authorizedEndMillis": 1793919600000,
                  "approverRole": "ADMIN",
                  "approverId": "ADM-001",
                  "status": "PENDIENTE",
                  "reason": "Apoyo en cierre de turno",
                  "decisionNote": null,
                  "createdAtMillis": 1793920200000,
                  "syncState": "PENDIENTE"
                }]
                """.formatted(id, workerId);
    }

    private String loteIntentosDe(String id, String workerId) {
        return """
                [{
                  "id": "%s",
                  "workerId": "%s",
                  "siteId": "FAENA-DEMO-01",
                  "timestampMillis": 1793617200000,
                  "type": "CHECK_IN",
                  "reason": "Fuera de la geocerca",
                  "latitude": -33.40,
                  "longitude": -70.60,
                  "accuracyMeters": 4.5,
                  "beaconId": "BEACON-01",
                  "syncState": "PENDIENTE"
                }]
                """.formatted(id, workerId);
    }

    private String loteIntentos(String... ids) {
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
                      "reason": "Fuera de la geocerca",
                      "latitude": -33.40,
                      "longitude": -70.60,
                      "accuracyMeters": 4.5,
                      "beaconId": "BEACON-01",
                      "syncState": "PENDIENTE"
                    }
                    """.formatted(ids[i]));
        }
        return lote.append(']').toString();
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
                      "createdAtMillis": 1793920200000,
                      "syncState": "PENDIENTE"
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
