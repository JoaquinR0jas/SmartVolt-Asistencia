package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.Sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Pruebas de la bandeja y el formulario de horas extra.
@OptIn(ExperimentalCoroutinesApi::class)
class HorasExtraViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val repositorio = mockk<Repositorio>()
    private val obrero = Usuario(
        id = "OBR-1",
        nombre = "Camila Rojas",
        correo = "camila@smartvolt.cl",
        rol = Rol.OBRERO,
        faenaId = "FAENA-DEMO-01"
    )
    private val admin = Usuario(
        id = "ADM-1",
        nombre = "Joaquín",
        correo = "admin@smartvolt.cl",
        rol = Rol.ADMIN,
        faenaId = "FAENA-DEMO-01"
    )
    private val solicitud = SolicitudHoraExtra(
        approvalId = "OT-1",
        workerId = "OBR-1",
        siteId = "FAENA-DEMO-01",
        dateMillis = 1793836800000,
        authorizedStartMillis = 1793901600000,
        authorizedEndMillis = 1793908800000,
        approverRole = "ADMIN",
        approverId = "",
        reason = "Cierre de turno"
    )

    @After
    fun cerrarSesion() {
        Sesion.cerrar()
    }

    @Test
    fun `el obrero carga solo sus solicitudes`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarSolicitudes(null, "OBR-1") } returns listOf(solicitud)

        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        assertEquals(listOf(solicitud), viewModel.uiState.value.solicitudes)
        assertFalse(viewModel.uiState.value.cargando)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `el admin carga las solicitudes de la faena`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarSolicitudes("FAENA-DEMO-01", null) } returns listOf(solicitud)

        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.solicitudes.size)
        coVerify(exactly = 1) { repositorio.listarSolicitudes("FAENA-DEMO-01", null) }
    }

    @Test
    fun `un error de carga queda en el estado`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } throws IOException("sin red")

        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.cargando)
    }

    @Test
    fun `el obrero crea una solicitud valida y recarga`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        coEvery { repositorio.crearSolicitud(any()) } returns solicitud
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.solicitar(LocalDate.of(2026, 12, 3), "18:00", "20:00", "Cierre de turno")
        advanceUntilIdle()

        assertEquals(
            "Solicitud enviada. Puedes revisar su estado aquí.",
            viewModel.uiState.value.mensaje
        )
        assertFalse(viewModel.uiState.value.guardando)
        coVerify(exactly = 1) { repositorio.crearSolicitud(any()) }
    }

    @Test
    fun `solo el obrero puede crear solicitudes`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.solicitar(LocalDate.of(2026, 12, 3), "18:00", "20:00", "Cierre de turno")
        advanceUntilIdle()

        assertEquals(
            "Solo el obrero puede crear una solicitud.",
            viewModel.uiState.value.mensaje
        )
        coVerify(exactly = 0) { repositorio.crearSolicitud(any()) }
    }

    @Test
    fun `una solicitud invalida muestra los errores`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.solicitar(null, "25:00", "20:00", "x")
        advanceUntilIdle()

        assertEquals("Usa el formato HH:mm.", viewModel.uiState.value.errores.desde)
        assertEquals("Selecciona una fecha.", viewModel.uiState.value.errores.fecha)
        assertTrue(viewModel.uiState.value.errores.hayErrores)
        coVerify(exactly = 0) { repositorio.crearSolicitud(any()) }
    }

    @Test
    fun `si falla el guardado de la solicitud se informa`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        coEvery { repositorio.crearSolicitud(any()) } throws IOException("sin red")
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.solicitar(LocalDate.of(2026, 12, 3), "18:00", "20:00", "Cierre de turno")
        advanceUntilIdle()

        assertEquals(
            "No se pudo guardar la solicitud. Intenta de nuevo.",
            viewModel.uiState.value.mensaje
        )
        assertNotNull(viewModel.uiState.value.error)
    }

    @Test
    fun `el admin aprueba y recarga`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns listOf(solicitud)
        coEvery {
            repositorio.decidirSolicitud("OT-1", SolicitudHoraExtra.APROBADA, "ADM-1", null)
        } returns solicitud.copy(status = SolicitudHoraExtra.APROBADA)
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.aprobar("OT-1")
        advanceUntilIdle()

        assertEquals("Solicitud aprobada.", viewModel.uiState.value.mensaje)
        coVerify(exactly = 1) {
            repositorio.decidirSolicitud("OT-1", SolicitudHoraExtra.APROBADA, "ADM-1", null)
        }
    }

    @Test
    fun `el admin rechaza con motivo`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns listOf(solicitud)
        coEvery {
            repositorio.decidirSolicitud("OT-1", SolicitudHoraExtra.RECHAZADA, "ADM-1", "Sin cupo")
        } returns solicitud.copy(status = SolicitudHoraExtra.RECHAZADA)
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.rechazar("OT-1", "  Sin cupo  ")
        advanceUntilIdle()

        assertEquals("Solicitud rechazada.", viewModel.uiState.value.mensaje)
        coVerify(exactly = 1) {
            repositorio.decidirSolicitud("OT-1", SolicitudHoraExtra.RECHAZADA, "ADM-1", "Sin cupo")
        }
    }

    @Test
    fun `rechazar sin motivo no llama al repositorio`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.rechazar("OT-1", "   ")
        advanceUntilIdle()

        coVerify(exactly = 0) { repositorio.decidirSolicitud(any(), any(), any(), any()) }
    }

    @Test
    fun `si falla la decision se informa el error`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        coEvery { repositorio.decidirSolicitud(any(), any(), any(), any()) } throws IOException("sin red")
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.aprobar("OT-1")
        advanceUntilIdle()

        assertEquals("No se pudo actualizar la solicitud.", viewModel.uiState.value.mensaje)
        assertNotNull(viewModel.uiState.value.error)
    }

    @Test
    fun `el obrero no puede aprobar ni rechazar`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        viewModel.aprobar("OT-1")
        viewModel.rechazar("OT-1", "Sin cupo")
        advanceUntilIdle()

        coVerify(exactly = 0) { repositorio.decidirSolicitud(any(), any(), any(), any()) }
    }

    @Test
    fun `limpiar mensaje deja el estado sin aviso`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()
        viewModel.limpiarMensaje()

        assertNull(viewModel.uiState.value.mensaje)
    }
}
