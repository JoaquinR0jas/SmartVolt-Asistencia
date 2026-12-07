package cl.smartvolt.asistencia.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Distancias de la geocerca que usa la app para validar la presencia en faena.
class GeocercaTest {

    @Test
    fun `el mismo punto da cero metros`() {
        val distancia = Geocerca.distanciaMetros(-33.4489, -70.6693, -33.4489, -70.6693)

        assertEquals(0.0, distancia, 0.001)
    }

    @Test
    fun `mil metros al sur se distinguen del centro`() {
        val distancia = Geocerca.distanciaMetros(-33.4489, -70.6693, -33.4579, -70.6693)

        assertTrue("Distancia inesperada: $distancia", distancia in 990.0..1_010.0)
    }

    @Test
    fun `los puntos casi antipodas no producen NaN`() {
        val distancia = Geocerca.distanciaMetros(0.0, 0.0, 0.0, 180.0)

        assertTrue("Distancia inesperada: $distancia", distancia in 20_000_000.0..20_050_000.0)
    }
}
