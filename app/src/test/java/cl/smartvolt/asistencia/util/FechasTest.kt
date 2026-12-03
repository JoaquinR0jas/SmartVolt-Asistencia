package cl.smartvolt.asistencia.util

import cl.smartvolt.asistencia.modelo.Asistencia
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Pruebas de formato de fechas y del resumen de la jornada.
class FechasTest {

    private val zona = ZoneId.systemDefault()

    private fun millis(fecha: LocalDate, hora: Int): Long =
        fecha.atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()

    private fun marca(tipo: String, valor: Long, id: String = "A-$valor"): Asistencia = Asistencia(
        id = id,
        workerId = "OBR-1",
        siteId = "FAENA-DEMO-01",
        timestampMillis = valor,
        type = tipo
    )

    @Test
    fun `hora y fecha usan formatos cortos`() {
        val valor = millis(LocalDate.of(2026, 12, 3), 8)

        assertTrue(Regex("\\d{2}:\\d{2}").matches(Fechas.hora(valor)))
        assertTrue(Fechas.fechaHora(valor).contains("2026"))
        assertEquals(7, Fechas.fechaCorta(valor).length)
    }

    @Test
    fun `la fecha larga empieza con mayuscula`() {
        val texto = Fechas.fechaLarga()
        assertEquals(texto.replaceFirstChar { it.uppercase() }, texto)
    }

    @Test
    fun `el nombre del mes se muestra en espanol`() {
        assertEquals("Enero 2026", Fechas.nombreMes(YearMonth.of(2026, 1)))
        assertEquals("Diciembre 2026", Fechas.nombreMes(YearMonth.of(2026, 12)))
    }

    @Test
    fun `esHoy y esDelDia comparan la fecha local`() {
        val hoy = LocalDate.now(zona)

        assertTrue(Fechas.esHoy(millis(hoy, 12), zona))
        assertFalse(Fechas.esHoy(millis(hoy.minusDays(1), 12), zona))
        assertTrue(Fechas.esDelDia(millis(hoy, 12), hoy, zona))
        assertFalse(Fechas.esDelDia(millis(hoy, 12), hoy.minusDays(1), zona))
    }

    @Test
    fun `sin marcas la jornada queda vacia`() {
        val jornada = Fechas.estadoJornada(emptyList())

        assertNull(jornada.entrada)
        assertNull(jornada.salida)
        assertFalse(jornada.entradaAbierta)
        assertFalse(jornada.tieneEntrada)
        assertFalse(jornada.completa)
    }

    @Test
    fun `una entrada sin salida deja la jornada abierta`() {
        val hoy = LocalDate.now(zona)
        val jornada = Fechas.estadoJornada(
            listOf(marca(Asistencia.TYPE_CHECK_IN, millis(hoy, 8)))
        )

        assertTrue(jornada.tieneEntrada)
        assertFalse(jornada.tieneSalida)
        assertTrue(jornada.entradaAbierta)
        assertFalse(jornada.completa)
    }

    @Test
    fun `entrada y salida completan la jornada`() {
        val hoy = LocalDate.now(zona)
        val jornada = Fechas.estadoJornada(
            listOf(
                marca(Asistencia.TYPE_CHECK_OUT, millis(hoy, 18)),
                marca(Asistencia.TYPE_CHECK_IN, millis(hoy, 8))
            )
        )

        assertEquals(millis(hoy, 8), jornada.entrada)
        assertEquals(millis(hoy, 18), jornada.salida)
        assertFalse(jornada.entradaAbierta)
        assertTrue(jornada.completa)
    }

    @Test
    fun `una nueva entrada despues de la salida deja la jornada incompleta`() {
        val hoy = LocalDate.now(zona)
        val jornada = Fechas.estadoJornada(
            listOf(
                marca(Asistencia.TYPE_CHECK_IN, millis(hoy, 8), "A-1"),
                marca(Asistencia.TYPE_CHECK_OUT, millis(hoy, 12), "A-2"),
                marca(Asistencia.TYPE_CHECK_IN, millis(hoy, 13), "A-3")
            )
        )

        assertTrue(jornada.tieneEntrada)
        assertTrue(jornada.tieneSalida)
        assertTrue(jornada.entradaAbierta)
        assertFalse(jornada.completa)
    }

    @Test
    fun `una salida sin entrada no abre la jornada`() {
        val hoy = LocalDate.now(zona)
        val jornada = Fechas.estadoJornada(
            listOf(marca(Asistencia.TYPE_CHECK_OUT, millis(hoy, 18)))
        )

        assertFalse(jornada.tieneEntrada)
        assertTrue(jornada.tieneSalida)
        assertFalse(jornada.entradaAbierta)
    }

    @Test
    fun `las marcas de otros dias se ignoran`() {
        val hoy = LocalDate.now(zona)
        val jornada = Fechas.estadoJornada(
            listOf(
                marca(Asistencia.TYPE_CHECK_IN, millis(hoy.minusDays(1), 8)),
                marca(Asistencia.TYPE_CHECK_OUT, millis(hoy.minusDays(1), 18))
            )
        )

        assertNull(jornada.entrada)
        assertNull(jornada.salida)
    }

    @Test
    fun `el estado usa la fecha indicada`() {
        val ayer = LocalDate.now(zona).minusDays(1)
        val jornada = Fechas.estadoJornada(
            listOf(
                marca(Asistencia.TYPE_CHECK_IN, millis(ayer, 8)),
                marca(Asistencia.TYPE_CHECK_OUT, millis(ayer, 18))
            ),
            ayer
        )

        assertTrue(jornada.completa)
    }

    @Test
    fun `hora del clima muestra la hora o el texto original`() {
        assertTrue(Fechas.horaClima("").isEmpty())
        assertTrue(Fechas.horaClima("2026-12-03T10:30") == "10:30")
        assertTrue(Fechas.horaClima("sin hora") == "sin hora")
    }
}
