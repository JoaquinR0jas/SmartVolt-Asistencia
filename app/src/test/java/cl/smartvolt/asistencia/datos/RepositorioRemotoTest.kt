package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

// Pruebas del repositorio remoto contra el contrato de ApiService.
class RepositorioRemotoTest {

    private val api = mockk<ApiService>()
    private val repositorio = RepositorioRemoto(api)

    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300
    )
    private val usuario = Usuario(
        id = "USR-1",
        nombre = "Camila",
        correo = "camila@smartvolt.cl",
        rol = Rol.OBRERO,
        faenaId = "FAENA-DEMO-01",
        capatazId = "CAP-1"
    )
    private val asistencia = Asistencia(
        id = "A-1",
        workerId = "USR-1",
        siteId = "FAENA-DEMO-01",
        timestampMillis = 1000L,
        type = Asistencia.TYPE_CHECK_IN
    )
    private val solicitud = SolicitudHoraExtra(
        approvalId = "OT-1",
        workerId = "USR-1",
        siteId = "FAENA-DEMO-01",
        dateMillis = 1000L,
        authorizedStartMillis = 2000L,
        authorizedEndMillis = 3000L,
        approverRole = "ADMIN",
        approverId = "ADM-1"
    )

    @Test
    fun `obtener faena devuelve null cuando el backend responde 404`() = runTest {
        coEvery { api.obtenerFaena("FAENA-X") } throws httpError(404)

        assertNull(repositorio.obtenerFaena("FAENA-X"))
    }

    @Test
    fun `obtener faena propaga otros errores http`() = runTest {
        coEvery { api.obtenerFaena("FAENA-X") } throws httpError(500)
        try {
            repositorio.obtenerFaena("FAENA-X")
            fail("Debía lanzar la excepción")
        } catch (error: HttpException) {
            assertEquals(500, error.code())
        }
    }

    @Test
    fun `obtener faena devuelve la respuesta del servidor`() = runTest {
        coEvery { api.obtenerFaena("FAENA-DEMO-01") } returns faena

        assertEquals(faena, repositorio.obtenerFaena("FAENA-DEMO-01"))
    }

    @Test
    fun `guardar faena usa el siteId del modelo`() = runTest {
        coEvery { api.guardarFaena("FAENA-DEMO-01", faena) } returns faena

        assertEquals(faena, repositorio.guardarFaena(faena))
    }

    @Test
    fun `asistencias y solicitudes se delegan con sus filtros`() = runTest {
        coEvery { api.listarAsistencias("FAENA-DEMO-01", "USR-1") } returns listOf(asistencia)
        coEvery { api.crearAsistencia(asistencia) } returns asistencia
        coEvery { api.listarSolicitudes(null, "USR-1") } returns listOf(solicitud)
        coEvery { api.crearSolicitud(solicitud) } returns solicitud

        assertEquals(listOf(asistencia), repositorio.listarAsistencias("FAENA-DEMO-01", "USR-1"))
        assertEquals(asistencia, repositorio.guardarAsistencia(asistencia))
        assertEquals(listOf(solicitud), repositorio.listarSolicitudes(null, "USR-1"))
        assertEquals(solicitud, repositorio.crearSolicitud(solicitud))
    }

    @Test
    fun `decidir solicitud arma el cuerpo de la decision`() = runTest {
        val decision = slot<DecisionSolicitud>()
        coEvery { api.actualizarSolicitud("OT-1", capture(decision)) } returns solicitud

        val resultado = repositorio.decidirSolicitud(
            approvalId = "OT-1",
            estado = SolicitudHoraExtra.APROBADA,
            approverId = "ADM-1",
            nota = "Aprobada"
        )

        assertSame(solicitud, resultado)
        assertEquals("APROBADA", decision.captured.status)
        assertEquals("ADM-1", decision.captured.approverId)
        assertEquals("Aprobada", decision.captured.decisionNote)
    }

    @Test
    fun `usuarios y cuadrilla usan el contrato de usuarios`() = runTest {
        coEvery { api.listarUsuarios("CAPATAZ", "CAP-1") } returns listOf(usuario)
        coEvery { api.listarCuadrilla("CAP-1") } returns listOf(usuario)
        coEvery { api.crearUsuario(any()) } returns usuario
        coEvery { api.actualizarUsuario(any(), any()) } returns usuario
        coEvery { api.desactivarUsuario("USR-1") } returns Unit

        val nuevo = NuevoUsuario("Camila", "camila@smartvolt.cl", "clave123", "OBRERO", "CAP-1")
        val cambios = ActualizarUsuario(
            nombre = "Camila",
            correo = "camila@smartvolt.cl",
            rol = "OBRERO",
            capatazId = "CAP-1",
            activo = true
        )

        assertEquals(listOf(usuario), repositorio.listarUsuarios(Rol.CAPATAZ, "CAP-1"))
        assertEquals(listOf(usuario), repositorio.listarCuadrilla("CAP-1"))
        assertEquals(usuario, repositorio.crearUsuario(nuevo))
        assertEquals(usuario, repositorio.actualizarUsuario("USR-1", cambios))
        repositorio.desactivarUsuario("USR-1")

        coVerify(exactly = 1) { api.listarUsuarios("CAPATAZ", "CAP-1") }
        coVerify(exactly = 1) { api.desactivarUsuario("USR-1") }
    }

    @Test
    fun `los errores de red de escritura se propagan`() = runTest {
        coEvery { api.crearAsistencia(any()) } throws IOException("sin red")
        try {
            repositorio.guardarAsistencia(asistencia)
            fail("Debía lanzar la excepción")
        } catch (error: IOException) {
            assertNotNull(error.message)
        }
    }

    private fun httpError(code: Int): HttpException = HttpException(
        Response.error<Any>(code, "{}".toResponseBody())
    )
}
