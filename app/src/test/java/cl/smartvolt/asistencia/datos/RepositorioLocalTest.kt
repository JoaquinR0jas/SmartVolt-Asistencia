package cl.smartvolt.asistencia.datos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.repositorio.RepositorioOffline
import cl.smartvolt.asistencia.datos.local.SemillaLocal
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Reglas locales de usuarios, guardado offline y decisiones de horas extra.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositorioLocalTest {

    private lateinit var db: AppDatabase

    @Before
    fun preparar() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun cerrar() {
        db.close()
    }

    @Test
    fun `un fallo al encolar WorkManager no pierde la marca local`() = runTest {
        SemillaLocal.sembrar(db)
        val repositorio = repositorio(encolar = { throw IllegalStateException("sin WorkManager") })

        val guardada = repositorio.guardarAsistencia(marca())

        assertEquals(Asistencia.PENDING_SYNC, guardada.syncState)
        assertEquals(1, repositorio.listarAsistencias(null, null).size)
        assertEquals(1, repositorio.contarPendientes())
    }

    @Test
    fun `un obrero registrado sin capataz queda en la cuadrilla del capataz activo`() = runTest {
        SemillaLocal.sembrar(db)
        val repositorio = repositorio()

        val obrero = repositorio.registrarObrero(
            nombre = "Nuevo Obrero",
            correo = "nuevo@example.cl",
            clave = "clave123",
            capatazId = null
        )

        assertEquals(Rol.OBRERO, obrero.rol)
        assertEquals("CAP-001", obrero.capatazId)
        assertEquals(
            true,
            repositorio.listarCuadrilla("CAP-001").any { it.id == obrero.id }
        )
    }

    @Test
    fun `una solicitud ya decidida no se vuelve a decidir`() = runTest {
        SemillaLocal.sembrar(db)
        val repositorio = repositorio()
        val solicitud = repositorio.crearSolicitud(solicitud())

        val aprobada = repositorio.decidirSolicitud(
            approvalId = solicitud.approvalId,
            estado = SolicitudHoraExtra.APROBADA,
            approverId = "ADM-001",
            nota = "ok"
        )
        assertEquals(SolicitudHoraExtra.APROBADA, aprobada.status)

        try {
            repositorio.decidirSolicitud(
                approvalId = solicitud.approvalId,
                estado = SolicitudHoraExtra.RECHAZADA,
                approverId = "ADM-001",
                nota = "no"
            )
            fail("La segunda decisión debía fallar")
        } catch (esperado: IllegalArgumentException) {
            assertEquals("La solicitud ya fue decidida.", esperado.message)
        }

        val actual = repositorio.listarSolicitudes(null, null).single()
        assertEquals(SolicitudHoraExtra.APROBADA, actual.status)
    }

    private fun repositorio(
        encolar: () -> Unit = {}
    ): RepositorioOffline = RepositorioOffline(
        db = db,
        api = { error("Estas pruebas no usan la API") },
        encolarSync = encolar,
        asegurarSemilla = { SemillaLocal.sembrar(db) }
    )

    private fun marca(): Asistencia = Asistencia(
        id = UUID.randomUUID().toString(),
        workerId = "OBR-001",
        siteId = "FAENA-DEMO-01",
        timestampMillis = System.currentTimeMillis(),
        type = Asistencia.TYPE_CHECK_IN,
        latitude = -33.35,
        longitude = -70.52
    )

    private fun solicitud(): SolicitudHoraExtra {
        val ahora = System.currentTimeMillis()
        return SolicitudHoraExtra(
            approvalId = "OT-${UUID.randomUUID()}",
            workerId = "OBR-001",
            siteId = "FAENA-DEMO-01",
            dateMillis = ahora,
            authorizedStartMillis = ahora,
            authorizedEndMillis = ahora + 60 * 60 * 1000,
            approverRole = Rol.ADMIN.name,
            approverId = "",
            status = SolicitudHoraExtra.PENDIENTE,
            reason = "Cierre de turno"
        )
    }
}
