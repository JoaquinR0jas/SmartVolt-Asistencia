package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.util.Servidor
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

// Pruebas del interceptor que reescribe el origen de las llamadas al backend.
class ServidorInterceptorTest {

    @Test
    fun `reescribir cambia scheme host y puerto pero conserva path y query`() {
        val original = "https://viejo.ejemplo.cl/api/asistencias?siteId=F-1".toHttpUrl()
        val destino = "http://192.168.1.36:8080/".toHttpUrl()

        val nueva = ServidorInterceptor.reescribir(original, destino)

        assertEquals("http", nueva.scheme)
        assertEquals("192.168.1.36", nueva.host)
        assertEquals(8080, nueva.port)
        assertEquals("/api/asistencias", nueva.encodedPath)
        assertEquals("F-1", nueva.queryParameter("siteId"))
    }

    @Test
    fun `el interceptor reescribe la peticion en cadena`() {
        val cadena = mockk<Interceptor.Chain>()
        val original = Request.Builder()
            .url("https://smartvolt-api.onrender.com/api/health")
            .build()
        val capturada = slot<Request>()
        every { cadena.request() } returns original
        every { cadena.proceed(capture(capturada)) } returns Response.Builder()
            .request(original)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{}".toResponseBody())
            .build()

        val interceptor = ServidorInterceptor { "http://10.0.2.2:8080/" }
        val respuesta = interceptor.intercept(cadena)

        assertEquals(200, respuesta.code)
        assertEquals("http", capturada.captured.url.scheme)
        assertEquals("10.0.2.2", capturada.captured.url.host)
        assertEquals(8080, capturada.captured.url.port)
        assertEquals("/api/health", capturada.captured.url.encodedPath)
    }

    @Test
    fun `si la url configurada no es valida deja pasar la peticion original`() {
        val cadena = mockk<Interceptor.Chain>()
        val original = Request.Builder()
            .url("https://smartvolt-api.onrender.com/api/health")
            .build()
        val capturada = slot<Request>()
        every { cadena.request() } returns original
        every { cadena.proceed(capture(capturada)) } returns Response.Builder()
            .request(original)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{}".toResponseBody())
            .build()

        ServidorInterceptor { "http://exa mple cl" }.intercept(cadena)

        assertEquals("smartvolt-api.onrender.com", capturada.captured.url.host)
    }

    @Test
    fun `el cliente del backend se puede crear con y sin reescritura`() {
        val conReescritura = ApiCliente.crear("http://10.0.2.2:8080/")
        val directo = ApiCliente.crear("http://10.0.2.2:8080/", reescribirServidor = false)

        assertEquals(
            "cl.smartvolt.asistencia.datos.ApiService",
            conReescritura.javaClass.interfaces.first().name
        )
        assertEquals(
            "cl.smartvolt.asistencia.datos.ApiService",
            directo.javaClass.interfaces.first().name
        )
    }

    @Test
    fun `la url base configurada se puede consultar sin iniciar`() {
        assertEquals(Servidor.URL_POR_DEFECTO.length > 0, true)
    }
}
