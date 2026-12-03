package cl.smartvolt.asistencia.viewmodel

import cl.smartvolt.asistencia.modelo.Faena
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Pruebas de las propiedades calculadas del estado de Asistencia.
class AsistenciaUiStateTest {

    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones km 12",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300
    )

    @Test
    fun `sin faena no se esta dentro`() {
        assertFalse(AsistenciaUiState(faena = null).dentroDeFaena)
    }

    @Test
    fun `sin distancia se asume dentro del radio`() {
        assertTrue(AsistenciaUiState(faena = faena, distanciaMetros = null).dentroDeFaena)
    }

    @Test
    fun `la distancia se compara con el radio`() {
        assertTrue(AsistenciaUiState(faena = faena, distanciaMetros = 120.0).dentroDeFaena)
        assertFalse(AsistenciaUiState(faena = faena, distanciaMetros = 500.0).dentroDeFaena)
    }
}
