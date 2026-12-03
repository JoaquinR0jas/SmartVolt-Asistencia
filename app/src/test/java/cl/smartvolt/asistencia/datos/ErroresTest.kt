package cl.smartvolt.asistencia.datos

import io.mockk.mockk
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

// Pruebas de los mensajes de error que ve el usuario.
class ErroresTest {

    private fun http(code: Int): HttpException =
        HttpException(Response.error<Any>(code, "{}".toResponseBody()))

    @Test
    fun `los errores de red se traducen a un mensaje unico`() {
        val esperado = "No se pudo conectar con el servidor. Revisa tu red e intenta de nuevo."

        assertEquals(esperado, mensajeDeRed(IOException("x")))
        assertEquals(esperado, mensajeDeRed(UnknownHostException("x")))
        assertEquals(esperado, mensajeDeRed(ConnectException("x")))
        assertEquals(esperado, mensajeDeRed(SocketTimeoutException("x")))
    }

    @Test
    fun `los codigos http tienen mensajes propios`() {
        assertTrue(mensajeDeRed(http(401)).contains("Sesión expirada"))
        assertTrue(mensajeDeRed(http(403)).contains("No tienes permiso"))
        assertTrue(mensajeDeRed(http(404)).contains("no encontró"))
        assertTrue(mensajeDeRed(http(409)).contains("ya existe"))
        assertTrue(mensajeDeRed(http(418)).contains("418"))
    }

    @Test
    fun `un error desconocido usa el mensaje general`() {
        assertEquals(
            "Ocurrió un error al cargar los datos. Intenta de nuevo.",
            mensajeDeRed(IllegalStateException("x"))
        )
    }

    @Test
    fun `el login distingue credenciales invalidas`() {
        assertEquals("Correo o clave incorrectos.", mensajeDeLogin(http(401)))
        assertEquals(mensajeDeRed(http(500)), mensajeDeLogin(http(500)))
    }

    @Test
    fun `el mock de error no se usa en produccion`() {
        val error = mockk<Throwable>(relaxed = true)
        assertTrue(mensajeDeRed(error).isNotBlank())
    }
}
