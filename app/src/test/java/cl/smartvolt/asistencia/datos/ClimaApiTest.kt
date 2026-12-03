package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.ClimaActual
import cl.smartvolt.asistencia.modelo.ClimaRespuesta
import cl.smartvolt.asistencia.modelo.ClimaUnidades
import cl.smartvolt.asistencia.modelo.aClima
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

// Pruebas del modelo y repositorio de Open-Meteo.
class ClimaApiTest {

    @Test
    fun `mapea la respuesta actual con sus unidades`() {
        val respuesta = ClimaRespuesta(
            actual = ClimaActual(
                hora = "2026-12-03T10:00",
                temperatura = 12.5,
                viento = 7.2,
                precipitacion = 0.4
            ),
            unidades = ClimaUnidades(
                temperatura = "°C",
                viento = "km/h",
                precipitacion = "mm"
            )
        )

        val clima = respuesta.aClima()

        assertEquals(12.5, clima?.temperatura ?: 0.0, 0.001)
        assertEquals(7.2, clima?.viento ?: 0.0, 0.001)
        assertEquals(0.4, clima?.precipitacion ?: 0.0, 0.001)
        assertEquals("2026-12-03T10:00", clima?.hora)
        assertEquals("°C", clima?.unidadTemperatura)
        assertEquals("km/h", clima?.unidadViento)
        assertEquals("mm", clima?.unidadPrecipitacion)
    }

    @Test
    fun `usa unidades por defecto y hora vacia cuando faltan`() {
        val respuesta = ClimaRespuesta(
            actual = ClimaActual(temperatura = 10.0, viento = 5.0, precipitacion = 0.0)
        )

        val clima = respuesta.aClima()

        assertEquals("", clima?.hora)
        assertEquals("°C", clima?.unidadTemperatura)
        assertEquals("km/h", clima?.unidadViento)
        assertEquals("mm", clima?.unidadPrecipitacion)
    }

    @Test
    fun `sin bloque current no hay clima`() {
        assertNull(ClimaRespuesta().aClima())
    }

    @Test
    fun `si falta viento o lluvia no hay clima`() {
        assertNull(
            ClimaRespuesta(
                actual = ClimaActual(temperatura = 1.0, viento = null, precipitacion = 0.0)
            ).aClima()
        )
        assertNull(
            ClimaRespuesta(
                actual = ClimaActual(temperatura = 1.0, viento = 2.0, precipitacion = null)
            ).aClima()
        )
    }

    @Test
    fun `las unidades parciales usan el valor por defecto`() {
        val clima = ClimaRespuesta(
            actual = ClimaActual(temperatura = 1.0, viento = 2.0, precipitacion = 3.0),
            unidades = ClimaUnidades(temperatura = "°F")
        ).aClima()

        assertEquals("°F", clima?.unidadTemperatura)
        assertEquals("km/h", clima?.unidadViento)
        assertEquals("mm", clima?.unidadPrecipitacion)
    }

    @Test
    fun `si falta un dato obligatorio no hay clima`() {
        assertNull(ClimaRespuesta(actual = ClimaActual(temperatura = null)).aClima())
    }

    @Test
    fun `el repositorio devuelve el clima mapeado`() = runTest {
        val api = mockk<ClimaApiService>()
        coEvery { api.actual(-33.35, -70.52) } returns ClimaRespuesta(
            actual = ClimaActual(
                hora = "2026-12-03T10:00",
                temperatura = 11.0,
                viento = 4.0,
                precipitacion = 0.0
            )
        )
        val repositorio = ClimaRepositorioRemoto(api)

        val clima = repositorio.obtener(-33.35, -70.52)

        assertEquals(11.0, clima.temperatura, 0.001)
    }

    @Test
    fun `el repositorio falla si la respuesta viene vacia`() = runTest {
        val api = mockk<ClimaApiService>()
        coEvery { api.actual(any(), any()) } returns ClimaRespuesta(actual = null)
        val repositorio = ClimaRepositorioRemoto(api)

        try {
            repositorio.obtener(1.0, 2.0)
            fail("Debía fallar")
        } catch (error: IllegalStateException) {
            assertEquals("El servicio de clima no devolvió datos.", error.message)
        }
    }

    @Test
    fun `el cliente de clima se construye con la url base`() {
        val api = ClimaApiCliente.crear("https://api.open-meteo.com/")
        assertEquals(
            "cl.smartvolt.asistencia.datos.ClimaApiService",
            api.javaClass.interfaces.first().name
        )
    }

    @Test
    fun `los campos actuales incluyen temperatura viento y lluvia`() {
        assertEquals(
            "temperature_2m,wind_speed_10m,precipitation",
            ClimaApiService.CAMPOS_ACTUALES
        )
        assertEquals("https://api.open-meteo.com/", ClimaApiCliente.URL_BASE)
    }
}
