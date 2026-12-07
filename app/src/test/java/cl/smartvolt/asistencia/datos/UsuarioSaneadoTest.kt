package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.datos.local.UsuarioLocal
import cl.smartvolt.asistencia.datos.local.aSaneado
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// El DTO que viaja al backend no debe contener claveHash ni ningun dato de
// autenticacion. Esta prueba protege ese contrato aunque cambie el mapeo.
class UsuarioSaneadoTest {

    private val local = UsuarioLocal(
        id = "OBR-001",
        nombre = "Valentina Vargas",
        correo = "obrero@smartvolt.cl",
        claveHash = "pbkdf2\$120000\$salt\$hashsecreto",
        rol = "OBRERO",
        faenaId = "FAENA-DEMO-01",
        capatazId = "CAP-001",
        activo = true,
        creadoMillis = 1790000000000
    )

    @Test
    fun `el perfil saneado copia solo los campos visibles`() {
        val saneado = local.aSaneado()

        assertEquals("OBR-001", saneado.id)
        assertEquals("Valentina Vargas", saneado.nombre)
        assertEquals("obrero@smartvolt.cl", saneado.correo)
        assertEquals("OBRERO", saneado.rol)
        assertEquals("FAENA-DEMO-01", saneado.faenaId)
        assertEquals("CAP-001", saneado.capatazId)
        assertTrue(saneado.activo)
        assertEquals(1790000000000, saneado.creadoMillis)
    }

    @Test
    fun `el JSON enviado no contiene clave ni hash`() {
        val json = Gson().toJson(listOf(local.aSaneado()))

        assertTrue(json.contains("\"creadoMillis\""))
        assertTrue(json.contains("\"faenaId\""))
        assertFalse(json.contains("claveHash", ignoreCase = true))
        assertFalse(json.contains("pbkdf2", ignoreCase = true))
        assertFalse(json.contains("hashsecreto", ignoreCase = true))
        assertFalse(json.contains("\"clave\""))
    }
}
