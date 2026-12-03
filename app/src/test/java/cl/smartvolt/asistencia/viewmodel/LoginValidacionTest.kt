package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.AuthRepository
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

// Pruebas de validación del formulario de login.
@OptIn(ExperimentalCoroutinesApi::class)
class LoginValidacionTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val auth = mockk<AuthRepository>()

    @Test
    fun `correo y clave vacios muestran sus errores`() = runTest {
        val viewModel = LoginViewModel(auth)

        viewModel.ingresar()

        assertEquals("Ingresa tu correo electrónico.", viewModel.uiState.value.errorCorreo)
        assertEquals("Ingresa tu contraseña.", viewModel.uiState.value.errorContrasena)
        assertFalse(viewModel.uiState.value.cargando)
        coVerify(exactly = 0) { auth.login(any(), any()) }
    }

    @Test
    fun `una clave corta se rechaza`() = runTest {
        val viewModel = LoginViewModel(auth)
        viewModel.actualizarCorreo("camila@smartvolt.cl")
        viewModel.actualizarContrasena("123")

        viewModel.ingresar()

        assertEquals(
            "La contraseña debe tener al menos 6 caracteres.",
            viewModel.uiState.value.errorContrasena
        )
        coVerify(exactly = 0) { auth.login(any(), any()) }
    }

    @Test
    fun `escribir limpia los errores anteriores`() {
        val viewModel = LoginViewModel(auth)
        viewModel.ingresar()

        viewModel.actualizarCorreo("camila@smartvolt.cl")
        viewModel.actualizarContrasena("clave123")

        assertEquals("", viewModel.uiState.value.errorCorreo)
        assertEquals("", viewModel.uiState.value.errorContrasena)
    }
}
