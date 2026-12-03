package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Faena
import io.mockk.coEvery
import io.mockk.mockk
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// Pruebas de navegación de meses y carga del reporte mensual.
@OptIn(ExperimentalCoroutinesApi::class)
class ReporteViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val repositorio = mockk<Repositorio>()
    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones km 12",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300
    )

    private fun prepararRepositorio() {
        coEvery { repositorio.listarAsistencias(any(), any()) } returns emptyList()
        coEvery { repositorio.listarSolicitudes(any(), any()) } returns emptyList()
        coEvery { repositorio.listarUsuarios(any(), any()) } returns emptyList()
        coEvery { repositorio.obtenerFaena(any()) } returns faena
    }

    @Test
    fun `mes anterior retrocede un mes y recarga`() = runTest {
        prepararRepositorio()
        val viewModel = ReporteViewModel(repositorio)
        advanceUntilIdle()
        val inicial = viewModel.uiState.value.mes

        viewModel.mesAnterior()
        advanceUntilIdle()

        assertEquals(inicial.minusMonths(1), viewModel.uiState.value.mes)
        assertEquals("Faena Andes", viewModel.uiState.value.siteName)
    }

    @Test
    fun `mes siguiente vuelve al mes actual despues de retroceder`() = runTest {
        prepararRepositorio()
        val viewModel = ReporteViewModel(repositorio)
        advanceUntilIdle()
        val inicial = viewModel.uiState.value.mes

        viewModel.mesAnterior()
        advanceUntilIdle()
        viewModel.mesSiguiente()
        advanceUntilIdle()

        assertEquals(inicial, viewModel.uiState.value.mes)
    }

    @Test
    fun `el mes futuro queda bloqueado`() = runTest {
        prepararRepositorio()
        val viewModel = ReporteViewModel(repositorio)
        advanceUntilIdle()

        viewModel.mesSiguiente()
        advanceUntilIdle()

        assertEquals(YearMonth.now(), viewModel.uiState.value.mes)
    }
}
