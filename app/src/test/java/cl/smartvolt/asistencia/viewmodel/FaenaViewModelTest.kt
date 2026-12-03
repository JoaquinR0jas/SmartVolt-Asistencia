package cl.smartvolt.asistencia.viewmodel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.EstadoUbicacion
import cl.smartvolt.asistencia.util.ResultadoUbicacion
import cl.smartvolt.asistencia.util.Sesion
import cl.smartvolt.asistencia.util.Ubicacion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Pruebas del formulario de la faena: carga, validación y guardado.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FaenaViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val repositorio = mockk<Repositorio>()
    private val ubicacion = mockk<Ubicacion>()

    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones km 12",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300,
        perimeterVersion = 3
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

    private fun crear(): FaenaViewModel = FaenaViewModel(app, repositorio, ubicacion)

    @Test
    fun `carga la faena y formatea las coordenadas`() = runTest {
        coEvery { repositorio.obtenerFaena("FAENA-DEMO-01") } returns faena

        val viewModel = crear()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertFalse(estado.cargando)
        assertEquals("Faena Andes", estado.nombre)
        assertEquals("300", estado.radio)
        assertEquals("-33.350000", estado.latitud)
        assertEquals("-70.520000", estado.longitud)
        assertEquals(-33.35, estado.latitudPreview ?: 0.0, 0.0001)
        assertNull(estado.error)
    }

    @Test
    fun `sin faena deja el formulario vacio y avisa`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns null

        val viewModel = crear()
        advanceUntilIdle()

        assertEquals("", viewModel.uiState.value.nombre)
        assertEquals(
            "Faena no configurada. Completa los datos para crearla.",
            viewModel.uiState.value.mensaje
        )
    }

    @Test
    fun `un error de carga queda en el estado`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } throws IOException("sin red")

        val viewModel = crear()
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.cargando)
    }

    @Test
    fun `los campos limpian sus errores al escribir`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.onNombre("Otra faena")
        viewModel.onDireccion("Otra dirección 123")
        viewModel.onRadio("450")
        viewModel.onLatitud("-33,40")
        viewModel.onLongitud("-70,60")
        viewModel.onRadio("12a")

        val estado = viewModel.uiState.value
        assertEquals("Otra faena", estado.nombre)
        assertEquals("Otra dirección 123", estado.direccion)
        assertEquals("450", estado.radio)
        assertEquals("-33,40", estado.latitud)
        assertEquals("-70,60", estado.longitud)
        assertEquals(-33.4, estado.latitudPreview ?: 0.0, 0.0001)
        assertEquals(-70.6, estado.longitudPreview ?: 0.0, 0.0001)
    }

    @Test
    fun `una faena invalida no llega al servidor`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.onNombre("")
        viewModel.onRadio("5")
        viewModel.guardar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errores.hayErrores)
        coVerify(exactly = 0) { repositorio.guardarFaena(any()) }
    }

    @Test
    fun `guardar una faena valida sube la version y recarga`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        val guardada = slot<Faena>()
        coEvery { repositorio.guardarFaena(capture(guardada)) } answers { firstArg() }
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.onNombre("Faena Nueva")
        viewModel.onDireccion("Nueva dirección 456")
        viewModel.onRadio("500")
        viewModel.onLatitud("-33.40")
        viewModel.onLongitud("-70.60")
        viewModel.guardar()
        advanceUntilIdle()

        assertEquals("Faena Nueva", guardada.captured.name)
        assertEquals(4, guardada.captured.perimeterVersion)
        assertTrue(viewModel.uiState.value.guardado)
        assertEquals("Faena actualizada.", viewModel.uiState.value.mensaje)
    }

    @Test
    fun `un error al guardar la faena se informa`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { repositorio.guardarFaena(any()) } throws IOException("sin red")
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.onNombre("Faena Nueva")
        viewModel.onDireccion("Nueva dirección 456")
        viewModel.onRadio("500")
        viewModel.onLatitud("-33.40")
        viewModel.onLongitud("-70.60")
        viewModel.guardar()
        advanceUntilIdle()

        assertEquals(
            "No se pudo guardar la faena. Intenta de nuevo.",
            viewModel.uiState.value.mensaje
        )
        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.guardando)
    }

    @Test
    fun `usar ubicacion actual completa las coordenadas`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery {
            ubicacion.obtener()
        } returns ResultadoUbicacion(
            estado = EstadoUbicacion.LISTA,
            latitude = -33.36,
            longitude = -70.53
        )
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.usarUbicacionActual()
        advanceUntilIdle()

        assertEquals("-33.360000", viewModel.uiState.value.latitud)
        assertEquals("-70.530000", viewModel.uiState.value.longitud)
        assertEquals(
            "Se usó la ubicación actual del teléfono.",
            viewModel.uiState.value.mensaje
        )
        assertFalse(viewModel.uiState.value.ubicacionEnCurso)
    }

    @Test
    fun `si no hay ubicacion avisa al usuario`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { ubicacion.obtener() } returns ResultadoUbicacion(EstadoUbicacion.SIN_PERMISO)
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.usarUbicacionActual()
        advanceUntilIdle()

        assertEquals(
            "No se pudo leer la ubicación. Revisa permisos y GPS.",
            viewModel.uiState.value.mensaje
        )
    }

    @Test
    fun `si la lectura de ubicacion falla avisa al usuario`() = runTest {
        coEvery { repositorio.obtenerFaena(any()) } returns faena
        coEvery { ubicacion.obtener() } throws IOException("sin gps")
        val viewModel = crear()
        advanceUntilIdle()

        viewModel.usarUbicacionActual()
        advanceUntilIdle()

        assertEquals("No se pudo leer la ubicación.", viewModel.uiState.value.mensaje)
        assertFalse(viewModel.uiState.value.ubicacionEnCurso)
    }
}
