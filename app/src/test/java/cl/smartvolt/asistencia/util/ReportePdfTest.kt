package cl.smartvolt.asistencia.util

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

// El dibujo del PDF usa PdfDocument nativo de Android y no corre en la JVM de
// pruebas unitarias. Aquí se cubre el nombre del archivo; el contenido se
// verifica manualmente en el emulador (ver README).
class ReportePdfTest {

    @Test
    fun `el nombre del archivo incluye el mes`() {
        assertEquals(
            "registro-smartvolt-2026-12.pdf",
            ReportePdf.nombreArchivo(YearMonth.of(2026, 12))
        )
        assertEquals(
            "registro-smartvolt-2026-01.pdf",
            ReportePdf.nombreArchivo(YearMonth.of(2026, 1))
        )
    }
}
