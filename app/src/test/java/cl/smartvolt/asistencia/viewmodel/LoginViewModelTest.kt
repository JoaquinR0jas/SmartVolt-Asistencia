package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.datos.LoginResponse
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.Sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

// Pruebas del login remoto con el repositorio de autenticación mockeado.
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val auth = mockk<AuthRepository>()
    private val viewModel = LoginViewModel(auth)

    private val administrador = Usuario(
        id = "ADM-001",
        nombre = "Joaquin Rojas",
        correo = "joaq.rojasl@duocuc.cl",
        rol = Rol.ADMIN,
        faenaId = "FAENA-DEMO-01",
        capatazId = null,
        activo = true
    )

    @Before
    fun limpiarSesion() {
        Sesion.cerrar()
    }

    @After
    fun cerrarSesion() {
        Sesion.cerrar()
    }

    @Test
    fun `correo invalido muestra error y no consulta el repositorio`() = runTest {
        viewModel.actualizarCorreo("correo-sin-arroba")
        viewModel.actualizarContrasena("admin1234")

        viewModel.ingresar()
        advanceUntilIdle()

        assertEquals(
            "El correo no tiene un formato válido.",
            viewModel.uiState.value.errorCorreo
        )
        assertFalse(viewModel.uiState.value.sesionIniciada)
        coVerify(exactly = 0) { auth.login(any(), any()) }
    }

    @Test
    fun `clave vacia muestra error`() = runTest {
        viewModel.actualizarCorreo("joaq.rojasl@duocuc.cl")
        viewModel.actualizarContrasena("")

        viewModel.ingresar()
        advanceUntilIdle()

        assertEquals("Ingresa tu contraseña.", viewModel.uiState.value.errorContrasena)
        coVerify(exactly = 0) { auth.login(any(), any()) }
    }

    @Test
    fun `credenciales correctas guardan token y usuario en la sesion`() = runTest {
        coEvery {
            auth.login("joaq.rojasl@duocuc.cl", "admin1234")
        } returns LoginResponse(token = "token-123", usuario = administrador)
        viewModel.actualizarCorreo("joaq.rojasl@duocuc.cl")
        viewModel.actualizarContrasena("admin1234")

        viewModel.ingresar()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertTrue(estado.sesionIniciada)
        assertFalse(estado.mensajeEsError)
        assertEquals("token-123", Sesion.token)
        assertEquals(administrador, Sesion.usuario)
        coVerify(exactly = 1) { auth.login("joaq.rojasl@duocuc.cl", "admin1234") }
    }

    @Test
    fun `credenciales incorrectas muestran mensaje de error`() = runTest {
        val cuerpo = """{"error":"Correo o clave incorrectos"}"""
            .toResponseBody("application/json".toMediaType())
        coEvery {
            auth.login("joaq.rojasl@duocuc.cl", "otraclave")
        } throws HttpException(Response.error<Any>(401, cuerpo))
        viewModel.actualizarCorreo("joaq.rojasl@duocuc.cl")
        viewModel.actualizarContrasena("otraclave")

        viewModel.ingresar()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertFalse(estado.sesionIniciada)
        assertTrue(estado.mensajeEsError)
        assertEquals("Correo o clave incorrectos.", estado.mensaje)
        assertNull(Sesion.usuario)
        assertNull(Sesion.token)
    }
}
