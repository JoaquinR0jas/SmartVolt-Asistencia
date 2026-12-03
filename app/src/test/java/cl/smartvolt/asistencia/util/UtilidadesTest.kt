package cl.smartvolt.asistencia.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Pruebas de las validaciones de cuenta y de la URL del mapa estático.
class UtilidadesTest {

    @Test
    fun `nombre valido e invalido`() {
        assertEquals("", CuentaValidacion.errorNombre("Camila Rojas"))
        assertEquals("Ingresa tu nombre.", CuentaValidacion.errorNombre("  "))
        assertEquals(
            "El nombre debe tener al menos 3 caracteres.",
            CuentaValidacion.errorNombre("Jo")
        )
        assertEquals(
            "El nombre no puede superar los 80 caracteres.",
            CuentaValidacion.errorNombre("x".repeat(81))
        )
    }

    @Test
    fun `correo valido e invalido`() {
        assertEquals("", CuentaValidacion.errorCorreo("camila@smartvolt.cl"))
        assertEquals("Ingresa tu correo electrónico.", CuentaValidacion.errorCorreo(""))
        assertEquals(
            "El correo no tiene un formato válido.",
            CuentaValidacion.errorCorreo("camila.smartvolt.cl")
        )
    }

    @Test
    fun `clave valida e invalida`() {
        assertEquals("", CuentaValidacion.errorClave("clave123"))
        assertEquals("Ingresa una contraseña.", CuentaValidacion.errorClave(""))
        assertEquals(
            "La contraseña debe tener al menos 6 caracteres.",
            CuentaValidacion.errorClave("123")
        )
    }

    @Test
    fun `repeticion de clave`() {
        assertEquals("", CuentaValidacion.errorRepeticion("clave123", "clave123"))
        assertEquals("Repite la contraseña.", CuentaValidacion.errorRepeticion("clave123", ""))
        assertEquals(
            "Las contraseñas no coinciden.",
            CuentaValidacion.errorRepeticion("clave123", "otra123")
        )
    }

    @Test
    fun `la url del mapa incluye coordenadas y token`() {
        val url = Mapa.urlEstatica(-33.35, -70.52)

        assertTrue(url.startsWith("https://api.mapbox.com/styles/v1/mapbox/dark-v11/static/"))
        assertTrue(url.contains("(-70.52000,-33.35000)"))
        assertTrue(url.contains("640x300@2x"))
        assertTrue(url.contains("access_token=pk."))
    }

    @Test
    fun `la url del mapa acepta zoom y tamano`() {
        val url = Mapa.urlEstatica(10.0, 20.0, zoom = 12, width = 300, height = 200)

        assertTrue(url.contains("20.00000,10.00000,12,0"))
        assertTrue(url.contains("300x200@2x"))
    }
}
