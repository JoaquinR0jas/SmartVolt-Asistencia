package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.Sesion
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

// Pruebas del panel de faena: presentes, salidas y pendientes del día.
@OptIn(ExperimentalCoroutinesApi::class)
class PanelViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val repositorio = mockk<Repositorio>()
    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300
    )

    @Before
    fun iniciarSesion() {
        Sesion.iniciar(
            Usuario(
                id = "ADM-1",
                nombre = "Admin",
                correo = "admin@smartvolt.cl",
                rol = Rol.ADMIN,
                faenaId = "FAENA-DEMO-01"
            ),
            "token"
        )
    }

    @After
    fun cerrarSesion() {
        Sesion.cerrar()
    }

    @Test
    fun `calcula presentes salidas y pendientes de hoy`() = runTest {
        val hoy = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val marcas = listOf(
            Asistencia(
                "A-1", "OBR-1", "FAENA-DEMO-01", hoy + 1000,
                Asistencia.TYPE_CHECK_IN, syncState = "SYNCED"
            ),
            Asistencia(
                "A-2", "OBR-2", "FAENA-DEMO-01", hoy + 2000,
                Asistencia.TYPE_CHECK_IN, syncState = "SYNCED"
            ),
            Asistencia(
                "A-3", "OBR-2", "FAENA-DEMO-01", hoy + 3000,
                Asistencia.TYPE_CHECK_OUT, syncState = "SYNCED"
            ),
            Asistencia(
                "A-4", "OBR-1", "FAENA-DEMO-01", hoy - 100_000,
                Asistencia.TYPE_CHECK_OUT, syncState = "SYNCED"
            ),
            Asistencia(
                "A-5", "OBR-3", "FAENA-DEMO-01", hoy + 4000, Asistencia.TYPE_CHECK_IN,
                syncState = Asistencia.PENDING_SYNC
            )
        )
        coEvery { repositorio.obtenerFaena("FAENA-DEMO-01") } returns faena
        coEvery { repositorio.listarAsistencias("FAENA-DEMO-01", null) } returns marcas
        coEvery { repositorio.listarUsuarios() } returns listOf(
            Usuario("OBR-1", "Camila", "c@x.cl", Rol.OBRERO, "FAENA-DEMO-01"),
            Usuario("OBR-2", "Diego", "d@x.cl", Rol.OBRERO, "FAENA-DEMO-01")
        )

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertFalse(estado.cargando)
        assertEquals(faena, estado.faena)
        assertEquals(4, estado.marcasHoy.size)
        assertEquals(3, estado.totalTrabajadores)
        assertEquals(2, estado.presentes)
        assertEquals(1, estado.conSalida)
        assertEquals(1, estado.pendientes)
        assertEquals("Camila", estado.nombres["OBR-1"])
        assertNull(estado.error)
    }

    @Test
    fun `si falla la lista de usuarios igual muestra el panel`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarUsuarios() } throws IOException("sin red")

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertTrue(estado.nombres.isEmpty())
        assertEquals(0, estado.totalTrabajadores)
        assertNull(estado.error)
    }

    @Test
    fun `una faena nula usa la faena por defecto`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns null
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarUsuarios() } returns emptyList()

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("Faena Andes", viewModel.uiState.value.faena.name)
    }

    @Test
    fun `un error de red queda en el estado`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } throws IOException("sin red")

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.cargando)
        assertNotNull(viewModel.uiState.value.error)
    }

    @Test
    fun `el capataz obtiene los nombres desde su cuadrilla`() = runTest {
        Sesion.iniciar(
            Usuario(
                id = "CAP-1",
                nombre = "Rodrigo",
                correo = "cap@smartvolt.cl",
                rol = Rol.CAPATAZ,
                faenaId = "FAENA-DEMO-01"
            ),
            "token"
        )
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarCuadrilla("CAP-1") } returns listOf(
            Usuario("OBR-1", "Camila", "c@x.cl", Rol.OBRERO, "FAENA-DEMO-01", "CAP-1")
        )

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("Camila", viewModel.uiState.value.nombres["OBR-1"])
    }

    @Test
    fun `el capataz sin id no pide cuadrilla`() = runTest {
        Sesion.iniciar(
            Usuario(
                id = "",
                nombre = "Rodrigo",
                correo = "cap@smartvolt.cl",
                rol = Rol.CAPATAZ,
                faenaId = "FAENA-DEMO-01"
            ),
            "token"
        )
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.nombres.isEmpty())
    }

    @Test
    fun `si falla la cuadrilla igual muestra el panel`() = runTest {
        Sesion.iniciar(
            Usuario(
                id = "CAP-1",
                nombre = "Rodrigo",
                correo = "cap@smartvolt.cl",
                rol = Rol.CAPATAZ,
                faenaId = "FAENA-DEMO-01"
            ),
            "token"
        )
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarCuadrilla("CAP-1") } throws IOException("sin red")

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.nombres.isEmpty())
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `sin sesion el panel sigue cargando`() = runTest {
        Sesion.cerrar()
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarUsuarios() } returns emptyList()

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.cargando)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `si se cancela la carga no se muestra error de red`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } throws CancellationException("cancelado")

        val viewModel = PanelViewModel(repositorio)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
    }
}
