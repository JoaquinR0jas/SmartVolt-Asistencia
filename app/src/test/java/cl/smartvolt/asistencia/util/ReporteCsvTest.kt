package cl.smartvolt.asistencia.util

import cl.smartvolt.asistencia.modelo.MonthlyReport
import cl.smartvolt.asistencia.modelo.ReportDay
import cl.smartvolt.asistencia.modelo.ReportWorker
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Pruebas del CSV del reporte mensual.
class ReporteCsvTest {

    private val zona = ZoneId.of("America/Santiago")
    private val dia = LocalDate.of(2026, 12, 3)

    private fun millis(hora: Int): Long =
        dia.atTime(hora, 30).atZone(zona).toInstant().toEpochMilli()

    private val reporte = MonthlyReport(
        month = YearMonth.of(2026, 12),
        workers = listOf(
            ReportWorker(
                workerId = "OBR-1",
                workerName = "Camila; Rojas",
                days = listOf(
                    ReportDay(
                        date = dia,
                        firstCheckInMillis = millis(8),
                        lastCheckOutMillis = millis(18),
                        attendanceMinutes = 540,
                        overtimeMinutes = 60,
                        openAtEnd = false
                    ),
                    ReportDay(
                        date = dia.plusDays(1),
                        firstCheckInMillis = millis(8),
                        lastCheckOutMillis = null,
                        attendanceMinutes = 480,
                        overtimeMinutes = 0,
                        openAtEnd = true
                    )
                ),
                pendingRequests = 1
            )
        )
    )

    @Test
    fun `el nombre del archivo incluye el mes`() {
        assertEquals("registro-smartvolt-2026-12.csv", ReporteCsv.nombreArchivo(reporte.month))
    }

    @Test
    fun `el contenido tiene encabezado BOM y filas`() {
        val csv = ReporteCsv.contenido(reporte, zona)
        val lineas = csv.lines()

        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(lineas.first().contains("Fecha;Trabajador;Identificador"))
        assertEquals(1, lineas.count { it.startsWith("2026-12-03") })
        assertTrue(csv.contains("Camila, Rojas"))
        assertTrue(csv.contains(";Sí;"))
        assertTrue(csv.contains("9,00"))
        assertTrue(csv.contains("TOTAL;;;;;"))
        assertEquals(5, lineas.size)
    }

    @Test
    fun `sin trabajadores igual imprime el total`() {
        val vacio = MonthlyReport(month = YearMonth.of(2026, 12), workers = emptyList())

        val csv = ReporteCsv.contenido(vacio, zona)

        assertEquals(3, csv.lines().size)
        assertTrue(csv.contains("TOTAL"))
    }
}
