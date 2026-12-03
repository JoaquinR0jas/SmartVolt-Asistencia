package cl.smartvolt.asistencia.modelo

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Pruebas de los modelos y de sus propiedades calculadas.
class ModeloTest {

    @Test
    fun `los roles tienen etiqueta y cuatro valores`() {
        assertEquals(4, Rol.entries.size)
        assertEquals("Administrador", Rol.ADMIN.etiqueta)
        assertEquals("Supervisor", Rol.SUPERVISOR.etiqueta)
        assertEquals("Capataz", Rol.CAPATAZ.etiqueta)
        assertEquals("Obrero", Rol.OBRERO.etiqueta)
    }

    @Test
    fun `asistencia distingue entrada y salida`() {
        val entrada = Asistencia("A", "W", "S", 1, Asistencia.TYPE_CHECK_IN)
        val salida = entrada.copy(type = Asistencia.TYPE_CHECK_OUT)

        assertTrue(entrada.esEntrada)
        assertFalse(salida.esEntrada)
    }

    @Test
    fun `solicitud calcula fecha y estado`() {
        val solicitud = SolicitudHoraExtra(
            approvalId = "OT-1",
            workerId = "OBR-1",
            siteId = "FAENA-DEMO-01",
            dateMillis = 1793836800000,
            authorizedStartMillis = 1,
            authorizedEndMillis = 2,
            approverRole = "ADMIN",
            approverId = "ADM-1",
            status = SolicitudHoraExtra.APROBADA
        )

        assertEquals(LocalDate.of(2026, 11, 5), solicitud.fecha)
        assertEquals(EstadoSolicitud.APROBADA, solicitud.estado)
        assertEquals("Aprobada", solicitud.estado.etiqueta)
        assertEquals(EstadoSolicitud.PENDIENTE, solicitud.copy(status = "DESCONOCIDO").estado)
        assertEquals(EstadoSolicitud.RECHAZADA, solicitud.copy(status = "RECHAZADA").estado)
        assertEquals(EstadoSolicitud.CANCELADA, solicitud.copy(status = "CANCELADA").estado)
    }

    @Test
    fun `la faena por defecto tiene los datos esperados`() {
        val faena = faenaPorDefecto()

        assertEquals(Asistencia.SITE_ID, faena.siteId)
        assertEquals("Faena Andes", faena.name)
        assertEquals(300, faena.radiusMeters)
        assertTrue(faena.active)
        assertEquals(1, faena.perimeterVersion)
    }

    @Test
    fun `los totales del reporte suman dias y minutos`() {
        val dia = ReportDay(
            date = LocalDate.of(2026, 12, 3),
            firstCheckInMillis = 1,
            lastCheckOutMillis = 2,
            attendanceMinutes = 480,
            overtimeMinutes = 60,
            openAtEnd = false
        )
        val abierto = ReportDay(
            date = LocalDate.of(2026, 12, 4),
            firstCheckInMillis = 1,
            lastCheckOutMillis = null,
            attendanceMinutes = 120,
            overtimeMinutes = 0,
            openAtEnd = true
        )
        val trabajador = ReportWorker("OBR-1", "Camila", listOf(dia, abierto), 2)
        val reporte = MonthlyReport(YearMonth.of(2026, 12), listOf(trabajador))

        assertEquals(2, trabajador.daysWorked)
        assertEquals(600, trabajador.attendanceMinutes)
        assertEquals(60, trabajador.overtimeMinutes)
        assertEquals(660, trabajador.totalMinutes)
        assertEquals(1, trabajador.daysWithoutCheckOut)
        assertEquals(1, reporte.totalWorkers)
        assertEquals(2, reporte.totalDays)
        assertEquals(600, reporte.totalAttendanceMinutes)
        assertEquals(60, reporte.totalOvertimeMinutes)
        assertEquals(660, reporte.totalMinutes)
        assertEquals(2, reporte.totalPending)
        assertEquals(1, reporte.workersWithoutCheckOut)
        assertFalse(reporte.isEmpty)
        assertTrue(MonthlyReport(YearMonth.of(2026, 12), emptyList()).isEmpty)
        assertTrue(abierto.withoutCheckOut)
        assertEquals(540, dia.totalMinutes)
    }

    @Test
    fun `el formato de duracion y decimales es chileno`() {
        assertEquals("0 h", formatDuration(0))
        assertEquals("2 h", formatDuration(120))
        assertEquals("2 h 30 min", formatDuration(150))
        assertEquals("9,00", formatDecimalHours(540))
        assertEquals("8,50", formatDecimalHours(510))
    }

    @Test
    fun `usuario sin capataz tiene capataz nulo`() {
        val usuario = Usuario("U", "N", "c@x.cl", Rol.SUPERVISOR, "F")
        assertNull(usuario.capatazId)
        assertTrue(usuario.activo)
    }
}
