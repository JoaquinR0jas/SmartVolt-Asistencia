package cl.smartvolt.asistencia.util

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Pruebas adicionales de los límites de Validaciones.
class ValidacionesExtraTest {

    @Test
    fun `el nombre de la faena respeta minimo y maximo`() {
        val corto = Validaciones.validarFaena("AB", "Dirección 123", "300", "-33", "-70")
        val largo = Validaciones.validarFaena("x".repeat(61), "Dirección 123", "300", "-33", "-70")

        assertTrue((corto as Validaciones.ResultadoFaena.Invalida).errores.name.contains("al menos"))
        assertTrue((largo as Validaciones.ResultadoFaena.Invalida).errores.name.contains("superar"))
    }

    @Test
    fun `la direccion vacia corta y larga se rechazan`() {
        val vacia = Validaciones.validarFaena("Faena", "", "300", "-33", "-70")
        val corta = Validaciones.validarFaena("Faena", "abc", "300", "-33", "-70")
        val larga = Validaciones.validarFaena("Faena", "x".repeat(121), "300", "-33", "-70")

        assertTrue(
            (vacia as Validaciones.ResultadoFaena.Invalida).errores.address.contains("Escribe")
        )
        assertTrue(
            (corta as Validaciones.ResultadoFaena.Invalida).errores.address.contains("al menos")
        )
        assertTrue(
            (larga as Validaciones.ResultadoFaena.Invalida).errores.address.contains("superar")
        )
    }

    @Test
    fun `el radio debe ser numero y estar en rango`() {
        val texto = Validaciones.validarFaena("Faena", "Dirección 123", "abc", "-33", "-70")
        val negativo = Validaciones.validarFaena("Faena", "Dirección 123", "5", "-33", "-70")
        val grande = Validaciones.validarFaena("Faena", "Dirección 123", "1001", "-33", "-70")

        assertTrue(
            (texto as Validaciones.ResultadoFaena.Invalida).errores.radiusMeters.contains("número")
        )
        assertTrue((negativo as Validaciones.ResultadoFaena.Invalida).errores.hayErrores)
        assertTrue((grande as Validaciones.ResultadoFaena.Invalida).errores.hayErrores)
    }

    @Test
    fun `las coordenadas validan numero y rango`() {
        val latTexto = Validaciones.validarFaena("Faena", "Dirección 123", "300", "abc", "-70")
        val latRango = Validaciones.validarFaena("Faena", "Dirección 123", "300", "91", "-70")
        val lonTexto = Validaciones.validarFaena("Faena", "Dirección 123", "300", "-33", "abc")
        val lonRango = Validaciones.validarFaena("Faena", "Dirección 123", "300", "-33", "181")

        assertTrue(
            (latTexto as Validaciones.ResultadoFaena.Invalida).errores.latitude.contains("número")
        )
        assertTrue(
            (latRango as Validaciones.ResultadoFaena.Invalida).errores.latitude.contains("entre")
        )
        assertTrue(
            (lonTexto as Validaciones.ResultadoFaena.Invalida).errores.longitude.contains("número")
        )
        assertTrue(
            (lonRango as Validaciones.ResultadoFaena.Invalida).errores.longitude.contains("entre")
        )
    }

    @Test
    fun `ErroresFaena detecta cada campo`() {
        assertFalse(Validaciones.ErroresFaena().hayErrores)
        assertTrue(Validaciones.ErroresFaena(name = "x").hayErrores)
        assertTrue(Validaciones.ErroresFaena(address = "x").hayErrores)
        assertTrue(Validaciones.ErroresFaena(radiusMeters = "x").hayErrores)
        assertTrue(Validaciones.ErroresFaena(latitude = "x").hayErrores)
        assertTrue(Validaciones.ErroresFaena(longitude = "x").hayErrores)
    }

    @Test
    fun `ErroresHoraExtra detecta cada campo`() {
        assertFalse(Validaciones.ErroresHoraExtra().hayErrores)
        assertTrue(Validaciones.ErroresHoraExtra(desde = "x").hayErrores)
        assertTrue(Validaciones.ErroresHoraExtra(hasta = "x").hayErrores)
        assertTrue(Validaciones.ErroresHoraExtra(motivo = "x").hayErrores)
        assertTrue(Validaciones.ErroresHoraExtra(fecha = "x").hayErrores)
    }

    @Test
    fun `una hora mal formateada se rechaza`() {
        val desde = Validaciones.validarHoraExtra(
            LocalDate.of(2026, 11, 4), "25:00", "26:00", "Trabajo adicional"
        )
        val hasta = Validaciones.validarHoraExtra(
            LocalDate.of(2026, 11, 4), "18:00", "8:00", "Trabajo adicional"
        )

        assertTrue(
            (desde as Validaciones.ResultadoHoraExtra.Invalida).errores.desde.contains("HH:mm")
        )
        assertTrue(
            (hasta as Validaciones.ResultadoHoraExtra.Invalida).errores.hasta.contains("HH:mm")
        )
    }

    @Test
    fun `la fecha es obligatoria`() {
        val resultado = Validaciones.validarHoraExtra(null, "18:00", "20:00", "Trabajo adicional")

        val errores = (resultado as Validaciones.ResultadoHoraExtra.Invalida).errores
        assertEquals("Selecciona una fecha.", errores.fecha)
    }

    @Test
    fun `sin motivo se explica que falta`() {
        val resultado = Validaciones.validarHoraExtra(
            LocalDate.of(2026, 11, 4), "18:00", "20:00", "   "
        )

        assertTrue(
            (resultado as Validaciones.ResultadoHoraExtra.Invalida).errores.motivo.contains("Explica")
        )
    }
}
