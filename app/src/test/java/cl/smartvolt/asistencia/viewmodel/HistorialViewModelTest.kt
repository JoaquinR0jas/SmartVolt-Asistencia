package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.Sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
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

// Pruebas del historial: cada rol ve el alcance que le corresponde.
@OptIn(ExperimentalCoroutinesApi::class)
class HistorialViewModelTest {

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
    private val marcas = listOf(
        Asistencia("A-1", "OBR-1", "FAENA-DEMO-01", 1000, Asistencia.TYPE_CHECK_IN)
    )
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
    fun `el obrero ve solo sus marcas`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarAsistencias(null, "OBR-1") } returns marcas

        val viewModel = HistorialViewModel(repositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertEquals(marcas, estado.marcas)
        assertEquals("Trabajador Camila Rojas", estado.encabezado)
        assertNull(estado.error)
        coVerify(exactly = 1) { repositorio.listarAsistencias(null, "OBR-1") }
    }

    @Test
    fun `el admin ve toda la faena y su nombre`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarAsistencias("FAENA-DEMO-01", null) } returns marcas
        coEvery { repositorio.obtenerFaena("FAENA-DEMO-01") } returns faena

        val viewModel = HistorialViewModel(repositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertEquals(marcas, estado.marcas)
        assertEquals("Administrador - Faena Andes", estado.encabezado)
    }

    @Test
    fun `si la faena no existe el encabezado usa el siteId`() = runTest {
        Sesion.iniciar(admin, "token")
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.obtenerFaena(any()) } returns null

        val viewModel = HistorialViewModel(repositorio)
        advanceUntilIdle()

        assertEquals("Administrador - FAENA-DEMO-01", viewModel.uiState.value.encabezado)
    }

    @Test
    fun `un error de red queda en el estado`() = runTest {
        Sesion.iniciar(obrero, "token")
        coEvery { repositorio.listarAsistencias(any(), any()) } throws IOException("sin red")

        val viewModel = HistorialViewModel(repositorio)
        advanceUntilIdle()

        assertTrue(!viewModel.uiState.value.cargando)
        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.marcas.isNotEmpty())
    }
}
