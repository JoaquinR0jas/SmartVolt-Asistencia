package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.ClimaRepositorio
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Clima
import cl.smartvolt.asistencia.modelo.Faena
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Pruebas de la carga puntual de faena, marcas y clima en Inicio.
@OptIn(ExperimentalCoroutinesApi::class)
class InicioViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val repositorio = mockk<Repositorio>()
    private val climaRepositorio = mockk<ClimaRepositorio>()
    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones km 12",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300
    )
    private val clima = Clima(
        temperatura = 12.4,
        viento = 8.0,
        precipitacion = 0.0,
        hora = "2026-12-03T10:00"
    )

    @Test
    fun `carga la faena y las marcas del trabajador`() = runTest {
        val hoy = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val marcas = listOf(
            Asistencia(
                id = "A-01",
                workerId = "OP-001",
                siteId = "FAENA-DEMO-01",
                timestampMillis = hoy + 8 * 60 * 60 * 1000,
                type = Asistencia.TYPE_CHECK_IN,
                syncState = Asistencia.PENDING_SYNC
            ),
            Asistencia(
                id = "A-02",
                workerId = "OP-001",
                siteId = "FAENA-DEMO-01",
                timestampMillis = hoy + 9 * 60 * 60 * 1000,
                type = Asistencia.TYPE_CHECK_OUT,
                syncState = "SYNCED"
            )
        )
        coEvery { repositorio.obtenerFaena("FAENA-DEMO-01") } returns faena
        coEvery { repositorio.listarAsistencias(null, "OP-001") } returns marcas
        coEvery { climaRepositorio.obtener(any(), any()) } returns clima

        val viewModel = InicioViewModel(repositorio, climaRepositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertFalse(estado.cargando)
        assertEquals(faena, estado.faena)
        assertTrue(estado.jornada.tieneEntrada)
        assertTrue(estado.jornada.tieneSalida)
        assertEquals(1, estado.pendientes)
        assertEquals(clima, estado.clima)
        assertNull(estado.climaError)
        assertNull(estado.error)
    }

    @Test
    fun `un error de red queda en el estado y permite reintentar`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } throws IOException("sin red")

        val viewModel = InicioViewModel(repositorio, climaRepositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertFalse(estado.cargando)
        assertNotNull(estado.error)
        assertTrue(estado.error.orEmpty().contains("No se pudo conectar"))
    }

    @Test
    fun `si el clima falla se muestra el aviso sin romper el inicio`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { climaRepositorio.obtener(any(), any()) } throws IOException("sin clima")

        val viewModel = InicioViewModel(repositorio, climaRepositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertNull(estado.clima)
        assertEquals("No se pudo cargar el clima.", estado.climaError)
        assertNull(estado.error)
    }

    @Test
    fun `si la faena no existe usa la faena por defecto`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns null
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { climaRepositorio.obtener(any(), any()) } returns clima

        val viewModel = InicioViewModel(repositorio, climaRepositorio)
        advanceUntilIdle()

        assertEquals("Faena Andes", viewModel.uiState.value.faena.name)
    }
}
