package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.modelo.DemoAccount
import cl.smartvolt.asistencia.modelo.WorkerRole
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Pruebas del login local con el repositorio de autenticación mockeado.
class LoginViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val auth = mockk<AuthRepository>()
    private val viewModel = LoginViewModel(auth)

    private val cuentaDemo = DemoAccount(
        email = "obrero@smartvolt.cl",
        password = "demo1234",
        displayName = "Camila Rojas",
        workerId = "OP-001",
        role = WorkerRole.WORKER,
        roleLabel = "Obrero",
        siteId = "FAENA-DEMO-01",
        siteName = "Faena Andes - Frente Norte",
        position = "Operadora de maquinaria",
        shiftLabel = "Turno 08:00 a 17:00"
    )

    @Test
    fun `correo invalido muestra error y no consulta el repositorio`() {
        viewModel.actualizarCorreo("correo-sin-arroba")
        viewModel.actualizarContrasena("demo1234")

        val resultado = viewModel.ingresar()

        assertNull(resultado)
        assertEquals(
            "El correo no tiene un formato válido.",
            viewModel.uiState.value.errorCorreo
        )
        verify(exactly = 0) { auth.autenticar(any(), any()) }
    }

    @Test
    fun `clave vacia muestra error`() {
        viewModel.actualizarCorreo("obrero@smartvolt.cl")
        viewModel.actualizarContrasena("")

        val resultado = viewModel.ingresar()

        assertNull(resultado)
        assertEquals("Ingresa tu contraseña.", viewModel.uiState.value.errorContrasena)
        verify(exactly = 0) { auth.autenticar(any(), any()) }
    }

    @Test
    fun `credenciales correctas devuelven la cuenta`() {
        every {
            auth.autenticar("obrero@smartvolt.cl", "demo1234")
        } returns cuentaDemo
        viewModel.actualizarCorreo("obrero@smartvolt.cl")
        viewModel.actualizarContrasena("demo1234")

        val resultado = viewModel.ingresar()

        assertNotNull(resultado)
        assertEquals("OP-001", resultado?.workerId)
        assertTrue(viewModel.uiState.value.mensaje.startsWith("Bienvenido"))
        assertTrue(!viewModel.uiState.value.mensajeEsError)
        verify(exactly = 1) { auth.autenticar("obrero@smartvolt.cl", "demo1234") }
    }

    @Test
    fun `credenciales incorrectas muestran mensaje de error`() {
        every {
            auth.autenticar("obrero@smartvolt.cl", "otraclave")
        } returns null
        viewModel.actualizarCorreo("obrero@smartvolt.cl")
        viewModel.actualizarContrasena("otraclave")

        val resultado = viewModel.ingresar()

        assertNull(resultado)
        assertTrue(viewModel.uiState.value.mensajeEsError)
        assertEquals(
            "Credenciales no reconocidas. Usa una cuenta de demostración.",
            viewModel.uiState.value.mensaje
        )
    }
}
