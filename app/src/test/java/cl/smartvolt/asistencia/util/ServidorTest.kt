package cl.smartvolt.asistencia.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Pruebas de la URL configurable del servidor en SharedPreferences.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServidorTest {

    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `al iniciar guarda la url compilada por defecto`() {
        contexto.getSharedPreferences("smartvolt_servidor", Context.MODE_PRIVATE)
            .edit().clear().commit()

        Servidor.iniciar(contexto)

        assertEquals(BuildConfig.API_BASE_URL, Servidor.baseUrl())
    }

    @Test
    fun `guardar normaliza y persiste la url`() {
        Servidor.iniciar(contexto)

        val guardada = Servidor.guardar("192.168.1.36:8080")

        assertEquals("http://192.168.1.36:8080/", guardada)
        assertEquals("http://192.168.1.36:8080/", Servidor.baseUrl())
        assertEquals(
            "http://192.168.1.36:8080/",
            contexto.getSharedPreferences("smartvolt_servidor", Context.MODE_PRIVATE)
                .getString("base_url", null)
        )
    }

    @Test
    fun `normalizar conserva https y agrega la barra final`() {
        assertEquals(
            "https://smartvolt-api.onrender.com/",
            Servidor.normalizar("https://smartvolt-api.onrender.com")
        )
        assertEquals(
            "http://10.0.2.2:8080/",
            Servidor.normalizar("  http://10.0.2.2:8080  ")
        )
    }

    @Test
    fun `normalizar usa la url por defecto si viene vacia`() {
        assertEquals(Servidor.URL_POR_DEFECTO, Servidor.normalizar("   "))
    }

    @Test
    fun `urlBase convierte la cadena en HttpUrl`() {
        val url = Servidor.urlBase("https://ejemplo.cl/api")
        assertNotNull(url)
        assertEquals("https", url?.scheme)
        assertEquals("ejemplo.cl", url?.host)
    }

    @Test
    fun `urlBase devuelve null si la url no es valida`() {
        assertNull(Servidor.urlBase("http://exa mple cl"))
    }

    @Test
    fun `validar rechaza direcciones que no sirven`() {
        assertNull(Servidor.validar("https://ejemplo.cl"))
        assertNull(Servidor.validar("10.0.2.2:8080"))
        assertNotNull(Servidor.validar("http://exa mple cl"))
        assertNotNull(Servidor.validar("ftp://archivos.cl"))
        assertNull(Servidor.validar("   "))
    }

    @Test
    fun `guardar no cambia la url si es invalida`() {
        Servidor.iniciar(contexto)
        val antes = Servidor.baseUrl()

        val resultado = Servidor.guardar("http://exa mple cl")

        assertEquals(antes, resultado)
        assertEquals(antes, Servidor.baseUrl())
    }

    @Test
    fun `la url por defecto sale de buildconfig`() {
        assertEquals(BuildConfig.API_BASE_URL, Servidor.URL_POR_DEFECTO)
    }

    @Test
    fun `sin preferencias iniciadas usa la url compilada`() {
        val campo = Servidor::class.java.getDeclaredField("prefs")
        campo.isAccessible = true
        val anterior = campo.get(Servidor)
        try {
            campo.set(Servidor, null)

            assertEquals(BuildConfig.API_BASE_URL, Servidor.baseUrl())
            assertEquals("http://10.0.0.2:8080/", Servidor.guardar("10.0.0.2:8080"))
        } finally {
            campo.set(Servidor, anterior)
        }
    }
}
