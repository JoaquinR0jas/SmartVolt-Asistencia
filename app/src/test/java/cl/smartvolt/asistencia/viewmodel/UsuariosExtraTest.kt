package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.NuevoUsuario
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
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

// Pruebas adicionales de usuarios: validaciones, supervisor y errores.
@OptIn(ExperimentalCoroutinesApi::class)
class UsuariosExtraTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val repositorio = mockk<Repositorio>()
    private val capatazActivo = Usuario(
        "CAP-1", "Rodrigo", "capataz@smartvolt.cl", Rol.CAPATAZ, "FAENA-DEMO-01"
    )
    private val capatazInactivo = capatazActivo.copy(id = "CAP-2", activo = false)
    private val supervisor = Usuario(
        "SUP-1", "Paula", "supervisor@smartvolt.cl", Rol.SUPERVISOR, "FAENA-DEMO-01"
    )

    private fun preparar() {
        coEvery { repositorio.listarUsuarios(any(), any()) } returns
            listOf(capatazActivo, capatazInactivo, supervisor)
    }

    @Test
    fun `solo los capataces activos se pueden asignar`() = runTest {
        preparar()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        assertEquals(listOf(capatazActivo), viewModel.uiState.value.capataces)
    }

    @Test
    fun `crear supervisor no exige capataz`() = runTest {
        preparar()
        coEvery { repositorio.crearUsuario(any()) } returns supervisor
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.actualizarNombre("Paula Supervisora")
        viewModel.actualizarCorreo("supervisor@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.seleccionarRol(Rol.SUPERVISOR)
        viewModel.crear()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            repositorio.crearUsuario(
                NuevoUsuario(
                    "Paula Supervisora",
                    "supervisor@smartvolt.cl",
                    "clave123",
                    "SUPERVISOR",
                    null
                )
            )
        }
        assertEquals("Usuario creado.", viewModel.uiState.value.mensaje)
    }

    @Test
    fun `cambiar el rol limpia el capataz asignado`() = runTest {
        preparar()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.seleccionarRol(Rol.OBRERO)
        viewModel.seleccionarCapataz("CAP-1")
        assertEquals("CAP-1", viewModel.uiState.value.capatazId)

        viewModel.seleccionarRol(Rol.CAPATAZ)
        assertNull(viewModel.uiState.value.capatazId)
    }

    @Test
    fun `las validaciones de nombre correo y clave se acumulan`() = runTest {
        preparar()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.actualizarNombre("AB")
        viewModel.actualizarCorreo("sin-arroba")
        viewModel.actualizarClave("123")
        viewModel.crear()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertTrue(estado.errorNombre.contains("al menos"))
        assertTrue(estado.errorCorreo.contains("formato"))
        assertTrue(estado.errorClave.contains("al menos"))
        coVerify(exactly = 0) { repositorio.crearUsuario(any()) }
    }

    @Test
    fun `un nombre demasiado largo se rechaza`() = runTest {
        preparar()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.actualizarNombre("x".repeat(81))
        viewModel.actualizarCorreo("nuevo@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.crear()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.errorNombre.contains("superar"))
    }

    @Test
    fun `un error al crear deja mensaje de error`() = runTest {
        preparar()
        coEvery { repositorio.crearUsuario(any()) } throws IOException("sin red")
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.actualizarNombre("Nuevo Capataz")
        viewModel.actualizarCorreo("nuevo@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.seleccionarRol(Rol.CAPATAZ)
        viewModel.crear()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mensajeEsError)
        assertNotNull(viewModel.uiState.value.mensaje)
        assertFalse(viewModel.uiState.value.guardando)
    }

    @Test
    fun `un error al desactivar deja mensaje de error`() = runTest {
        preparar()
        coEvery { repositorio.desactivarUsuario(any()) } throws IOException("sin red")
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.desactivar("SUP-1")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mensajeEsError)
        assertNotNull(viewModel.uiState.value.mensaje)
    }

    @Test
    fun `un error de carga deja el estado con error`() = runTest {
        coEvery { repositorio.listarUsuarios(any(), any()) } throws IOException("sin red")

        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.cargando)
    }

    @Test
    fun `limpiar mensaje deja el aviso en null`() = runTest {
        preparar()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()
        viewModel.crear()
        advanceUntilIdle()

        viewModel.limpiarMensaje()

        assertNull(viewModel.uiState.value.mensaje)
    }

    @Test
    fun `el filtro supervisor muestra solo supervisores`() = runTest {
        preparar()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.filtrarPorRol(Rol.SUPERVISOR)

        assertEquals(listOf(supervisor), viewModel.uiState.value.visibles)
    }
}
