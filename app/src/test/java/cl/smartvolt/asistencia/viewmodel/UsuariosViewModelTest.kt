package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.NuevoUsuario
import cl.smartvolt.asistencia.datos.Repositorio
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Pruebas de la lista, creación y baja de usuarios del administrador.
@OptIn(ExperimentalCoroutinesApi::class)
class UsuariosViewModelTest {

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

    private val obrero = Usuario(
        id = "USR-OBR",
        nombre = "Camila Rojas",
        correo = "obrero@smartvolt.cl",
        rol = Rol.OBRERO,
        faenaId = "FAENA-DEMO-01",
        capatazId = "USR-CAP",
        activo = true
    )

    private fun prepararLista() {
        coEvery { repositorio.listarUsuarios(any(), any()) } returns listOf(capataz, obrero)
    }

    @Test
    fun `carga la lista y filtra por rol`() = runTest {
        prepararLista()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.usuarios.size)
        assertEquals(listOf(capataz), viewModel.uiState.value.capataces)

        viewModel.filtrarPorRol(Rol.OBRERO)

        assertEquals(listOf(obrero), viewModel.uiState.value.visibles)
        assertTrue(!viewModel.uiState.value.cargando)
    }

    @Test
    fun `crear obrero exige capataz`() = runTest {
        prepararLista()
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.actualizarNombre("Nuevo Obrero")
        viewModel.actualizarCorreo("nuevo@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.seleccionarRol(Rol.OBRERO)
        viewModel.crear()
        advanceUntilIdle()

        assertEquals("Selecciona el capataz del obrero.", viewModel.uiState.value.errorCapataz)
        coVerify(exactly = 0) { repositorio.crearUsuario(any()) }
    }

    @Test
    fun `crear obrero envia los datos al repositorio`() = runTest {
        prepararLista()
        coEvery { repositorio.crearUsuario(any()) } returns obrero
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.actualizarNombre("Camila Rojas")
        viewModel.actualizarCorreo("obrero@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.seleccionarRol(Rol.OBRERO)
        viewModel.seleccionarCapataz("USR-CAP")
        viewModel.crear()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            repositorio.crearUsuario(
                NuevoUsuario(
                    nombre = "Camila Rojas",
                    correo = "obrero@smartvolt.cl",
                    clave = "clave123",
                    rol = "OBRERO",
                    capatazId = "USR-CAP"
                )
            )
        }
        assertEquals("Usuario creado.", viewModel.uiState.value.mensaje)
        assertEquals("", viewModel.uiState.value.nombre)
    }

    @Test
    fun `crear capataz no envia capataz asignado`() = runTest {
        prepararLista()
        coEvery { repositorio.crearUsuario(any()) } returns capataz
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.actualizarNombre("Rodrigo Salas")
        viewModel.actualizarCorreo("capataz@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.seleccionarRol(Rol.CAPATAZ)
        viewModel.crear()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            repositorio.crearUsuario(
                NuevoUsuario(
                    nombre = "Rodrigo Salas",
                    correo = "capataz@smartvolt.cl",
                    clave = "clave123",
                    rol = "CAPATAZ",
                    capatazId = null
                )
            )
        }
    }

    @Test
    fun `desactivar llama a la baja logica del repositorio`() = runTest {
        prepararLista()
        coEvery { repositorio.desactivarUsuario("USR-OBR") } returns Unit
        val viewModel = UsuariosViewModel(repositorio)
        advanceUntilIdle()

        viewModel.desactivar("USR-OBR")
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.desactivarUsuario("USR-OBR") }
        assertEquals("Usuario desactivado.", viewModel.uiState.value.mensaje)
    }
}
