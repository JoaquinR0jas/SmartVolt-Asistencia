package cl.smartvolt.asistencia.modelo

import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Comprueba que los modelos usen exactamente los nombres de campo del JSON del backend.
class ContratoJsonTest {

    private val gson = Gson()

    @Test
    fun `usuario serializa y deserializa con los nombres del backend`() {
        val usuario = Usuario(
            id = "USR-001",
            nombre = "Camila Rojas",
            correo = "camila@smartvolt.cl",
            rol = Rol.OBRERO,
            faenaId = "FAENA-DEMO-01",
            capatazId = "USR-CAP",
            activo = true
        )

        val json = gson.toJson(usuario)
        val objeto = JsonParser.parseString(json).asJsonObject

        assertEquals(
            setOf("id", "nombre", "correo", "rol", "faenaId", "capatazId", "activo"),
            objeto.keySet()
        )
        assertEquals("OBRERO", objeto["rol"].asString)
        assertEquals("FAENA-DEMO-01", objeto["faenaId"].asString)
        assertEquals("USR-CAP", objeto["capatazId"].asString)
        assertTrue(objeto["activo"].asBoolean)

        val leido = gson.fromJson(json, Usuario::class.java)
        assertEquals(usuario, leido)
    }

    @Test
    fun `asistencia serializa y deserializa con los nombres del backend`() {
        val asistencia = Asistencia(
            id = "A-01",
            workerId = "USR-001",
            siteId = "FAENA-DEMO-01",
            timestampMillis = 1793865600000L,
            type = Asistencia.TYPE_CHECK_IN,
            latitude = -33.35,
            longitude = -70.52,
            accuracyMeters = 5.0f,
            beaconId = "BEACON-01",
            rssi = -60,
            mockSignal = false,
            syncState = "SYNCED"
        )

        val json = gson.toJson(asistencia)
        val objeto = JsonParser.parseString(json).asJsonObject

        assertEquals(
            setOf(
                "id", "workerId", "siteId", "timestampMillis", "type", "latitude",
                "longitude", "accuracyMeters", "beaconId", "rssi", "mockSignal", "syncState"
            ),
            objeto.keySet()
        )
        assertEquals("USR-001", objeto["workerId"].asString)
        assertEquals("FAENA-DEMO-01", objeto["siteId"].asString)
        assertFalse(objeto["mockSignal"].asBoolean)

        val leido = gson.fromJson(json, Asistencia::class.java)
        assertEquals(asistencia, leido)
    }

    @Test
    fun `faena serializa con los nombres del backend`() {
        val faena = Faena(
            siteId = "FAENA-DEMO-01",
            name = "Faena Andes",
            address = "Camino a Farellones km 12",
            latitude = -33.35,
            longitude = -70.52,
            radiusMeters = 300,
            perimeterVersion = 1,
            active = true
        )

        val json = gson.toJson(faena)
        val objeto = JsonParser.parseString(json).asJsonObject

        assertEquals(
            setOf(
                "siteId", "name", "address", "latitude", "longitude",
                "radiusMeters", "perimeterVersion", "active"
            ),
            objeto.keySet()
        )
        assertEquals(faena, gson.fromJson(json, Faena::class.java))
    }

    @Test
    fun `solicitud de hora extra serializa con los nombres del backend`() {
        val solicitud = SolicitudHoraExtra(
            approvalId = "OT-01",
            workerId = "USR-001",
            siteId = "FAENA-DEMO-01",
            dateMillis = 1793836800000L,
            authorizedStartMillis = 1793901600000L,
            authorizedEndMillis = 1793908800000L,
            approverRole = "ADMIN",
            approverId = "ADM-001",
            status = SolicitudHoraExtra.APROBADA,
            reason = "Apoyo en cierre de turno",
            decisionNote = "Aprobada",
            createdAtMillis = 1793912400000L
        )

        val json = gson.toJson(solicitud)
        val objeto = JsonParser.parseString(json).asJsonObject

        assertEquals(
            setOf(
                "approvalId", "workerId", "siteId", "dateMillis",
                "authorizedStartMillis", "authorizedEndMillis", "approverRole",
                "approverId", "status", "reason", "decisionNote", "createdAtMillis"
            ),
            objeto.keySet()
        )
        assertEquals(solicitud, gson.fromJson(json, SolicitudHoraExtra::class.java))
    }
}
