package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

// Pruebas del repositorio de autenticación y del mapeo de sus cuerpos JSON.
class AuthRepositoryTest {

    private val api = mockk<ApiService>()
    private val repositorio = AuthRepositoryRemoto(api)

    private val usuario = Usuario(
        id = "USR-1",
        nombre = "Camila Rojas",
        correo = "camila@smartvolt.cl",
        rol = Rol.OBRERO,
        faenaId = "FAENA-DEMO-01"
    )

    @Test
    fun `login recorta el correo y devuelve token y usuario`() = runTest {
        val cuerpo = slot<LoginRequest>()
        coEvery { api.login(capture(cuerpo)) } returns LoginResponse("token", usuario)

        val respuesta = repositorio.login("  camila@smartvolt.cl  ", "clave123")

        assertEquals("camila@smartvolt.cl", cuerpo.captured.correo)
        assertEquals("clave123", cuerpo.captured.clave)
        assertEquals("token", respuesta.token)
        assertSame(usuario, respuesta.usuario)
    }

    @Test
    fun `registro arma el cuerpo con los datos recortados`() = runTest {
        val cuerpo = slot<RegistroRequest>()
        coEvery { api.registrar(capture(cuerpo)) } returns LoginResponse("token", usuario)

        val respuesta = repositorio.registrar(" Camila Rojas ", " camila@smartvolt.cl ", "clave123")

        assertEquals("Camila Rojas", cuerpo.captured.nombre)
        assertEquals("camila@smartvolt.cl", cuerpo.captured.correo)
        assertEquals("clave123", cuerpo.captured.clave)
        assertEquals("token", respuesta.token)
    }

    @Test
    fun `recuperar envia el correo y devuelve la clave temporal`() = runTest {
        val cuerpo = slot<RecuperarRequest>()
        coEvery { api.recuperar(capture(cuerpo)) } returns RecuperarResponse(
            mensaje = "Clave temporal generada",
            claveTemporal = "SV-123456"
        )

        val respuesta = repositorio.recuperar(" camila@smartvolt.cl ")

        assertEquals("camila@smartvolt.cl", cuerpo.captured.correo)
        assertEquals("SV-123456", respuesta.claveTemporal)
    }

    @Test
    fun `perfil omite la clave cuando viene vacia`() = runTest {
        val cuerpo = slot<PerfilRequest>()
        coEvery { api.actualizarPerfil(capture(cuerpo)) } returns usuario

        repositorio.actualizarPerfil(" Camila ", " camila@smartvolt.cl ", "   ")

        assertEquals("Camila", cuerpo.captured.nombre)
        assertEquals("camila@smartvolt.cl", cuerpo.captured.correo)
        assertNull(cuerpo.captured.clave)
    }

    @Test
    fun `perfil envia la clave cuando se escribe una nueva`() = runTest {
        val cuerpo = slot<PerfilRequest>()
        coEvery { api.actualizarPerfil(capture(cuerpo)) } returns usuario

        repositorio.actualizarPerfil("Camila", "camila@smartvolt.cl", "nueva123")

        assertEquals("nueva123", cuerpo.captured.clave)
    }

    @Test
    fun `logout llama al endpoint de cierre`() = runTest {
        coEvery { api.logout() } returns Unit

        repositorio.logout()

        coVerify(exactly = 1) { api.logout() }
    }
}
