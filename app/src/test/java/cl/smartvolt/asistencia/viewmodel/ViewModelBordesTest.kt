package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.util.Sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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

// Pruebas de bordes: sesión ausente, faena inexistente y errores de red.
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelBordesTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val repositorio = mockk<Repositorio>()
    private val auth = mockk<AuthRepository>()
    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300
    )

    @After
    fun cerrarSesion() {
        Sesion.cerrar()
    }

    @Test
    fun `el reporte informa error de red`() = runTest {
        coEvery { repositorio.listarAsistencias(any(), any()) } throws IOException("sin red")

        val viewModel = ReporteViewModel(repositorio)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.cargando)
        assertNull(viewModel.uiState.value.reporte)
    }

    @Test
    fun `el reporte tolera que falle la lista de usuarios`() = runTest {
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarUsuarios(any(), any()) } throws IOException("sin usuarios")

        val viewModel = ReporteViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("Faena Andes", viewModel.uiState.value.siteName)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `el reporte descarta la carga vieja si cambia el mes`() = runTest {
        coEvery { repositorio.listarAsistencias(any(), any()) } coAnswers {
            delay(100)
            emptyList()
        }
        coEvery { repositorio.listarSolicitudes(any(), any()) } coAnswers {
            delay(100)
            emptyList()
        }
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarUsuarios(any(), any()) } returns emptyList()

        val viewModel = ReporteViewModel(repositorio)
        val inicial = viewModel.uiState.value.mes
        viewModel.mesAnterior()
        advanceUntilIdle()

        assertEquals(inicial.minusMonths(1), viewModel.uiState.value.mes)
        assertNotNull(viewModel.uiState.value.reporte)
    }

    @Test
    fun `la cuadrilla sin sesion avisa que no hay capataz`() = runTest {
        val viewModel = CuadrillaViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("No hay una sesión de capataz activa.", viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.cargando)
    }

    @Test
    fun `el reporte sin faena avisa que no esta configurada`() = runTest {
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        coEvery { repositorio.obtenerFaena(any()) } returns null
        coEvery { repositorio.listarUsuarios(any(), any()) } returns emptyList()

        val viewModel = ReporteViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("Faena no configurada", viewModel.uiState.value.siteName)
    }

    @Test
    fun `la cuadrilla con sesion sin id avisa que no hay capataz`() = runTest {
        Sesion.iniciar(
            cl.smartvolt.asistencia.modelo.Usuario(
                id = "  ",
                nombre = "Capataz",
                correo = "capataz@smartvolt.cl",
                rol = cl.smartvolt.asistencia.modelo.Rol.CAPATAZ,
                faenaId = "FAENA-DEMO-01"
            ),
            "token"
        )

        val viewModel = CuadrillaViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("No hay una sesión de capataz activa.", viewModel.uiState.value.error)
    }

    @Test
    fun `horas extra con rol supervisor no crea ni decide`() = runTest {
        Sesion.iniciar(
            cl.smartvolt.asistencia.modelo.Usuario(
                id = "SUP-1",
                nombre = "Supervisor",
                correo = "sup@smartvolt.cl",
                rol = cl.smartvolt.asistencia.modelo.Rol.SUPERVISOR,
                faenaId = "FAENA-DEMO-01"
            ),
            "token"
        )
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()

        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()
        viewModel.solicitar(null, "18:00", "20:00", "motivo")
        viewModel.aprobar("OT-1")
        advanceUntilIdle()

        assertEquals(
            "Solo el obrero puede crear una solicitud.",
            viewModel.uiState.value.mensaje
        )
        coVerify(exactly = 0) { repositorio.crearSolicitud(any()) }
        coVerify(exactly = 0) { repositorio.decidirSolicitud(any(), any(), any(), any()) }
    }

    @Test
    fun `el inicio sin sesion usa los identificadores de ejemplo`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns null
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        val clima = mockk<cl.smartvolt.asistencia.datos.ClimaRepositorio>()
        coEvery { clima.obtener(any(), any()) } returns
            cl.smartvolt.asistencia.modelo.Clima(10.0, 5.0, 0.0, "")

        val viewModel = InicioViewModel(repositorio, clima)
        advanceUntilIdle()

        assertEquals("Faena Andes", viewModel.uiState.value.faena.name)
        assertEquals(0, viewModel.uiState.value.pendientes)
    }

    @Test
    fun `el panel sin sesion funciona con los valores por defecto`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarUsuarios() } returns emptyList()

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.totalTrabajadores)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `el historial sin sesion muestra faena y marcas de la faena`() = runTest {
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.obtenerFaena(any()) } returns null

        val viewModel = HistorialViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("Faena - FAENA-DEMO-01", viewModel.uiState.value.encabezado)
    }

    @Test
    fun `horas extra sin sesion usa los valores por defecto`() = runTest {
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()

        val viewModel = HorasExtraViewModel(repositorio)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.solicitudes.isEmpty())
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `el perfil sin sesion parte vacio`() {
        val viewModel = PerfilViewModel(auth)

        assertEquals("", viewModel.uiState.value.nombre)
        assertEquals("", viewModel.uiState.value.correo)
    }

    @Test
    fun `el perfil con clave corta es invalido`() = runTest {
        val viewModel = PerfilViewModel(auth)
        viewModel.actualizarNombre("Camila Rojas")
        viewModel.actualizarCorreo("camila@smartvolt.cl")
        viewModel.actualizarClave("12")

        viewModel.guardar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errorClave.isNotEmpty())
    }

    @Test
    fun `registro con clave corta y sin repetir`() = runTest {
        val viewModel = RegistroViewModel(auth)
        viewModel.actualizarNombre("Camila")
        viewModel.actualizarCorreo("camila@smartvolt.cl")
        viewModel.actualizarClave("123")
        viewModel.actualizarRepeticion("")

        viewModel.registrar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errorClave.isNotEmpty())
        assertEquals("Repite la contraseña.", viewModel.uiState.value.errorRepetir)
    }

    @Test
    fun `recuperar con correo invalido no llama al backend`() = runTest {
        val viewModel = RecuperarViewModel(auth)
        viewModel.actualizarCorreo("correo-malo")

        viewModel.enviar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errorCorreo.isNotEmpty())
    }
}
