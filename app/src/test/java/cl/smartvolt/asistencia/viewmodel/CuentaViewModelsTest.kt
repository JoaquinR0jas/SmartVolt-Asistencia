package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.MainDispatcherRule
import cl.smartvolt.asistencia.datos.AuthRepository
import cl.smartvolt.asistencia.datos.LoginResponse
import cl.smartvolt.asistencia.datos.RecuperarResponse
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

// Pruebas de los formularios de registro, recuperación y perfil.
@OptIn(ExperimentalCoroutinesApi::class)
class CuentaViewModelsTest {

    @get:Rule
    val reglaDespachador = MainDispatcherRule()

    private val auth = mockk<AuthRepository>()
    private val usuario = Usuario(
        id = "USR-1",
        nombre = "Camila Rojas",
        correo = "camila@smartvolt.cl",
        rol = Rol.OBRERO,
        faenaId = "FAENA-DEMO-01"
    )

    @After
    fun limpiarSesion() {
        Sesion.cerrar()
    }

    @Test
    fun `registro valida los cuatro campos antes de llamar al backend`() = runTest {
        val viewModel = RegistroViewModel(auth)

        viewModel.registrar()
        advanceUntilIdle()

        assertEquals("Ingresa tu nombre.", viewModel.uiState.value.errorNombre)
        assertEquals("Ingresa tu correo electrónico.", viewModel.uiState.value.errorCorreo)
        assertEquals("Ingresa una contraseña.", viewModel.uiState.value.errorClave)
        assertEquals("Repite la contraseña.", viewModel.uiState.value.errorRepetir)
        coVerify(exactly = 0) { auth.registrar(any(), any(), any()) }
    }

    @Test
    fun `registro detecta correo invalido y claves distintas`() = runTest {
        val viewModel = RegistroViewModel(auth)
        viewModel.actualizarNombre("Jo")
        viewModel.actualizarCorreo("correo-sin-arroba")
        viewModel.actualizarClave("clave123")
        viewModel.actualizarRepeticion("otra123")

        viewModel.registrar()
        advanceUntilIdle()

        assertEquals("El nombre debe tener al menos 3 caracteres.", viewModel.uiState.value.errorNombre)
        assertEquals("El correo no tiene un formato válido.", viewModel.uiState.value.errorCorreo)
        assertEquals("Las contraseñas no coinciden.", viewModel.uiState.value.errorRepetir)
    }

    @Test
    fun `registro exitoso inicia sesion y navega`() = runTest {
        coEvery { auth.registrar("Camila Rojas", "camila@smartvolt.cl", "clave123") } returns
            LoginResponse("token-nuevo", usuario)
        val viewModel = RegistroViewModel(auth)
        viewModel.actualizarNombre("Camila Rojas")
        viewModel.actualizarCorreo("camila@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.actualizarRepeticion("clave123")

        viewModel.registrar()
        advanceUntilIdle()

        val estado = viewModel.uiState.value
        assertTrue(estado.registrado)
        assertFalse(estado.cargando)
        assertEquals("token-nuevo", Sesion.token)
        assertEquals(usuario, Sesion.usuario)
    }

    @Test
    fun `registro no envia dos veces mientras carga`() = runTest {
        coEvery { auth.registrar(any(), any(), any()) } coAnswers {
            kotlinx.coroutines.delay(100)
            LoginResponse("token", usuario)
        }
        val viewModel = RegistroViewModel(auth)
        viewModel.actualizarNombre("Camila Rojas")
        viewModel.actualizarCorreo("camila@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.actualizarRepeticion("clave123")

        viewModel.registrar()
        viewModel.registrar()
        advanceUntilIdle()

        coVerify(exactly = 1) { auth.registrar(any(), any(), any()) }
    }

    @Test
    fun `perfil no guarda dos veces mientras carga`() = runTest {
        Sesion.iniciar(usuario, "token")
        coEvery { auth.actualizarPerfil(any(), any(), any()) } coAnswers {
            kotlinx.coroutines.delay(100)
            usuario
        }
        val viewModel = PerfilViewModel(auth)

        viewModel.guardar()
        viewModel.guardar()
        advanceUntilIdle()

        coVerify(exactly = 1) { auth.actualizarPerfil(any(), any(), any()) }
    }

    @Test
    fun `registro con error de red queda con mensaje`() = runTest {
        coEvery { auth.registrar(any(), any(), any()) } throws IOException("sin red")
        val viewModel = RegistroViewModel(auth)
        viewModel.actualizarNombre("Camila Rojas")
        viewModel.actualizarCorreo("camila@smartvolt.cl")
        viewModel.actualizarClave("clave123")
        viewModel.actualizarRepeticion("clave123")

        viewModel.registrar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mensajeEsError)
        assertNotNull(viewModel.uiState.value.mensaje)
        assertFalse(viewModel.uiState.value.registrado)
    }

    @Test
    fun `recuperar valida el correo`() = runTest {
        val viewModel = RecuperarViewModel(auth)

        viewModel.enviar()
        advanceUntilIdle()

        assertEquals("Ingresa tu correo electrónico.", viewModel.uiState.value.errorCorreo)
        coVerify(exactly = 0) { auth.recuperar(any()) }
    }

    @Test
    fun `recuperar muestra la clave temporal`() = runTest {
        coEvery { auth.recuperar("camila@smartvolt.cl") } returns RecuperarResponse(
            mensaje = "Clave temporal generada",
            claveTemporal = "SV-998877"
        )
        val viewModel = RecuperarViewModel(auth)
        viewModel.actualizarCorreo("camila@smartvolt.cl")

        viewModel.enviar()
        advanceUntilIdle()

        assertEquals("SV-998877", viewModel.uiState.value.claveTemporal)
        assertEquals("Clave temporal generada", viewModel.uiState.value.mensaje)
        assertFalse(viewModel.uiState.value.mensajeEsError)
    }

    @Test
    fun `recuperar sin clave usa el mensaje por defecto`() = runTest {
        coEvery { auth.recuperar(any()) } returns RecuperarResponse(mensaje = "", claveTemporal = null)
        val viewModel = RecuperarViewModel(auth)
        viewModel.actualizarCorreo("camila@smartvolt.cl")

        viewModel.enviar()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.claveTemporal)
        assertEquals(
            "Si el correo está registrado, recibirás una clave temporal.",
            viewModel.uiState.value.mensaje
        )
    }

    @Test
    fun `recuperar con error de red muestra el mensaje`() = runTest {
        coEvery { auth.recuperar(any()) } throws IOException("sin red")
        val viewModel = RecuperarViewModel(auth)
        viewModel.actualizarCorreo("camila@smartvolt.cl")

        viewModel.enviar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mensajeEsError)
        assertNotNull(viewModel.uiState.value.mensaje)
    }

    @Test
    fun `perfil parte con los datos de la sesion`() {
        Sesion.iniciar(usuario, "token")

        val viewModel = PerfilViewModel(auth)

        assertEquals("Camila Rojas", viewModel.uiState.value.nombre)
        assertEquals("camila@smartvolt.cl", viewModel.uiState.value.correo)
    }

    @Test
    fun `perfil valida nombre, correo y clave opcional`() = runTest {
        Sesion.iniciar(usuario, "token")
        val viewModel = PerfilViewModel(auth)
        viewModel.actualizarNombre("")
        viewModel.actualizarCorreo("mal")
        viewModel.actualizarClave("123")

        viewModel.guardar()
        advanceUntilIdle()

        assertEquals("Ingresa tu nombre.", viewModel.uiState.value.errorNombre)
        assertEquals("El correo no tiene un formato válido.", viewModel.uiState.value.errorCorreo)
        assertEquals(
            "La contraseña debe tener al menos 6 caracteres.",
            viewModel.uiState.value.errorClave
        )
        coVerify(exactly = 0) { auth.actualizarPerfil(any(), any(), any()) }
    }

    @Test
    fun `perfil guarda y actualiza la sesion`() = runTest {
        Sesion.iniciar(usuario, "token")
        val actualizado = usuario.copy(nombre = "Camila Rojas Díaz")
        coEvery {
            auth.actualizarPerfil("Camila Rojas Díaz", "camila@smartvolt.cl", "")
        } returns actualizado
        val viewModel = PerfilViewModel(auth)
        viewModel.actualizarNombre("Camila Rojas Díaz")

        viewModel.guardar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.guardado)
        assertEquals("Perfil actualizado.", viewModel.uiState.value.mensaje)
        assertEquals(actualizado, Sesion.usuario)
        assertEquals("", viewModel.uiState.value.clave)
    }

    @Test
    fun `perfil con error de red no cambia la sesion`() = runTest {
        Sesion.iniciar(usuario, "token")
        coEvery { auth.actualizarPerfil(any(), any(), any()) } throws IOException("sin red")
        val viewModel = PerfilViewModel(auth)

        viewModel.guardar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.mensajeEsError)
        assertEquals(usuario, Sesion.usuario)
    }
}
