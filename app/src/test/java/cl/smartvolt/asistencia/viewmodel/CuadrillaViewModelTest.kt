package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.Sesion
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

// Pruebas de la cuadrilla del capataz y de la última marca por obrero.
@OptIn(ExperimentalCoroutinesApi::class)
class CuadrillaViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val repositorio = mockk<Repositorio>()

    private val capataz = Usuario(
        id = "USR-CAP",
        nombre = "Rodrigo Salas",
        correo = "capataz@smartvolt.cl",
        rol = Rol.CAPATAZ,
        faenaId = "FAENA-DEMO-01",
        activo = true
    )

    private val obreros = listOf(
        Usuario(
            id = "USR-OBR-1",
            nombre = "Camila Rojas",
            correo = "camila@smartvolt.cl",
            rol = Rol.OBRERO,
            faenaId = "FAENA-DEMO-01",
            capatazId = "USR-CAP",
            activo = true
        ),
        Usuario(
            id = "USR-OBR-2",
            nombre = "Diego Pérez",
            correo = "diego@smartvolt.cl",
            rol = Rol.OBRERO,
            faenaId = "FAENA-DEMO-01",
            capatazId = "USR-CAP",
            activo = true
        )
    )

    @Before
    fun iniciarSesion() {
        Sesion.iniciar(capataz, "token-capataz")
    }

    @After
    fun cerrarSesion() {
        Sesion.cerrar()
    }

    @Test
    fun `carga los obreros y su ultima marca`() = runTest {
        coEvery { repositorio.listarCuadrilla("USR-CAP") } returns obreros
        coEvery { repositorio.listarAsistencias("FAENA-DEMO-01", null) } returns listOf(
            Asistencia(
                id = "A-1",
                workerId = "USR-OBR-1",
                siteId = "FAENA-DEMO-01",
                timestampMillis = 1000L,
                type = Asistencia.TYPE_CHECK_IN
            ),
            Asistencia(
                id = "A-2",
                workerId = "USR-OBR-1",
                siteId = "FAENA-DEMO-01",
                timestampMillis = 5000L,
                type = Asistencia.TYPE_CHECK_OUT
            )
        )

        val viewModel = CuadrillaViewModel(repositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertEquals(obreros, estado.obreros)
        assertEquals(5000L, estado.ultimasMarcas["USR-OBR-1"])
        assertTrue(!estado.ultimasMarcas.containsKey("USR-OBR-2"))
        assertTrue(!estado.cargando)
    }

    @Test
    fun `si fallan las marcas igual muestra la cuadrilla`() = runTest {
        coEvery { repositorio.listarCuadrilla("USR-CAP") } returns obreros
        coEvery { repositorio.listarAsistencias("FAENA-DEMO-01", null) } throws IOException("sin red")

        val viewModel = CuadrillaViewModel(repositorio)
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertEquals(2, estado.obreros.size)
        assertTrue(estado.ultimasMarcas.isEmpty())
        assertEquals(null, estado.error)
    }

    @Test
    fun `un error al listar la cuadrilla queda en el estado`() = runTest {
        coEvery { repositorio.listarCuadrilla("USR-CAP") } throws IOException("sin red")

        val viewModel = CuadrillaViewModel(repositorio)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
    }
}
