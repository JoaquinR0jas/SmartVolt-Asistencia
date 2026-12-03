package cl.smartvolt.asistencia.modelo

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Pruebas de emparejamiento de marcas en el reporte mensual.
class ReporteMensualExtraTest {

    private val zona = ZoneId.of("America/Santiago")
    private val mes = YearMonth.of(2026, 12)

    private fun millis(dia: Int, hora: Int, minuto: Int = 0): Long =
        LocalDate.of(2026, 12, dia).atTime(hora, minuto).atZone(zona).toInstant().toEpochMilli()

    private fun marca(id: String, dia: Int, hora: Int, tipo: String, minuto: Int = 0) =
        Asistencia(
            id = id,
            workerId = "OBR-1",
            siteId = "FAENA-DEMO-01",
            timestampMillis = millis(dia, hora, minuto),
            type = tipo
        )

    @Test
    fun `dos jornadas en el dia suman todos los tramos`() {
        val reporte = MonthlyReportCalculator.build(
            events = listOf(
                marca("A-1", 1, 8, Asistencia.TYPE_CHECK_IN),
                marca("A-2", 1, 12, Asistencia.TYPE_CHECK_OUT),
                marca("A-3", 1, 13, Asistencia.TYPE_CHECK_IN),
                marca("A-4", 1, 17, Asistencia.TYPE_CHECK_OUT)
            ),
            approvals = emptyList(),
            month = mes,
            zone = zona,
            nameOf = { "Camila" }
        )

        val dia = reporte.workers.single().days.single()
        assertEquals(480, dia.attendanceMinutes)
        assertEquals(millis(1, 8), dia.firstCheckInMillis)
        assertEquals(millis(1, 17), dia.lastCheckOutMillis)
        assertTrue(!dia.openAtEnd)
    }

    @Test
    fun `una segunda entrada sin salida se ignora`() {
        val reporte = MonthlyReportCalculator.build(
            events = listOf(
                marca("A-1", 7, 8, Asistencia.TYPE_CHECK_IN),
                marca("A-2", 7, 9, Asistencia.TYPE_CHECK_IN),
                marca("A-3", 7, 17, Asistencia.TYPE_CHECK_OUT)
            ),
            approvals = emptyList(),
            month = mes,
            zone = zona,
            nameOf = { "Camila" }
        )

        val dia = reporte.workers.single().days.single()
        assertEquals(540, dia.attendanceMinutes)
    }

    @Test
    fun `una salida sin entrada no suma minutos`() {
        val reporte = MonthlyReportCalculator.build(
            events = listOf(marca("A-1", 2, 18, Asistencia.TYPE_CHECK_OUT)),
            approvals = emptyList(),
            month = mes,
            zone = zona,
            nameOf = { "Camila" }
        )

        val dia = reporte.workers.single().days.single()
        assertEquals(0, dia.attendanceMinutes)
        assertEquals(null, dia.firstCheckInMillis)
        assertEquals(null, dia.lastCheckOutMillis)
    }

    @Test
    fun `una marca desconocida se ignora y deja la jornada abierta`() {
        val reporte = MonthlyReportCalculator.build(
            events = listOf(
                marca("A-1", 3, 8, Asistencia.TYPE_CHECK_IN),
                marca("A-2", 3, 12, "PAUSA")
            ),
            approvals = emptyList(),
            month = mes,
            zone = zona,
            nameOf = { "Camila" }
        )

        val dia = reporte.workers.single().days.single()
        assertTrue(dia.openAtEnd)
        assertEquals(0, dia.attendanceMinutes)
    }

    @Test
    fun `una salida anterior a la entrada no genera minutos negativos`() {
        val reporte = MonthlyReportCalculator.build(
            events = listOf(
                marca("A-1", 4, 18, Asistencia.TYPE_CHECK_IN),
                marca("A-2", 4, 8, Asistencia.TYPE_CHECK_OUT)
            ),
            approvals = emptyList(),
            month = mes,
            zone = zona,
            nameOf = { "Camila" }
        )

        val dia = reporte.workers.single().days.single()
        assertEquals(0, dia.attendanceMinutes)
        assertTrue(dia.openAtEnd)
    }

    @Test
    fun `las horas extra con termino anterior no suman`() {
        val solicitud = SolicitudHoraExtra(
            approvalId = "OT-1",
            workerId = "OBR-1",
            siteId = "FAENA-DEMO-01",
            dateMillis = millis(5, 0),
            authorizedStartMillis = millis(5, 20),
            authorizedEndMillis = millis(5, 18),
            approverRole = "ADMIN",
            approverId = "ADM-1",
            status = SolicitudHoraExtra.APROBADA
        )
        val reporte = MonthlyReportCalculator.build(
            events = emptyList(),
            approvals = listOf(solicitud),
            month = mes,
            zone = zona,
            nameOf = { "Camila" }
        )

        val dia = reporte.workers.single().days.single()
        assertEquals(0, dia.overtimeMinutes)
    }

    @Test
    fun `las solicitudes pendientes se cuentan sin sumar horas`() {
        val solicitud = SolicitudHoraExtra(
            approvalId = "OT-2",
            workerId = "OBR-2",
            siteId = "FAENA-DEMO-01",
            dateMillis = millis(6, 0),
            authorizedStartMillis = millis(6, 18),
            authorizedEndMillis = millis(6, 20),
            approverRole = "ADMIN",
            approverId = "",
            status = SolicitudHoraExtra.PENDIENTE
        )
        val reporte = MonthlyReportCalculator.build(
            events = emptyList(),
            approvals = listOf(solicitud),
            month = mes,
            zone = zona,
            nameOf = { id -> "Trabajador $id" }
        )

        val trabajador = reporte.workers.single()
        assertEquals(1, trabajador.pendingRequests)
        assertEquals(0, trabajador.overtimeMinutes)
        assertEquals("Trabajador OBR-2", trabajador.workerName)
    }

    @Test
    fun `las marcas de otro mes se ignoran`() {
        val reporte = MonthlyReportCalculator.build(
            events = listOf(
                Asistencia(
                    "A-1",
                    "OBR-1",
                    "FAENA-DEMO-01",
                    LocalDate.of(2026, 11, 30).atTime(8, 0)
                        .atZone(zona).toInstant().toEpochMilli(),
                    Asistencia.TYPE_CHECK_IN
                )
            ),
            approvals = emptyList(),
            month = mes,
            zone = zona,
            nameOf = { "Camila" }
        )

        assertTrue(reporte.isEmpty)
    }
}
