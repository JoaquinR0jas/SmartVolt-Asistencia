package cl.smartvolt.asistencia.datos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.local.aDominio
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.viewmodel.leyoDeCache
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response

// Pruebas de la caché Room: lectura remota, respaldo local y escritura.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositorioConCacheTest {

    private lateinit var db: AppDatabase
    private lateinit var remoto: Repositorio
    private lateinit var repositorio: RepositorioConCache

    private val faena = Faena(
        siteId = "FAENA-DEMO-01",
        name = "Faena Andes",
        address = "Camino a Farellones km 12",
        latitude = -33.35,
        longitude = -70.52,
        radiusMeters = 300,
        perimeterVersion = 4
    )
    private val capataz = Usuario(
        id = "CAP-1",
        nombre = "Rodrigo Salas",
        correo = "capataz@smartvolt.cl",
        rol = Rol.CAPATAZ,
        faenaId = "FAENA-DEMO-01"
    )
    private val obrero = Usuario(
        id = "OBR-1",
        nombre = "Camila Rojas",
        correo = "camila@smartvolt.cl",
        rol = Rol.OBRERO,
        faenaId = "FAENA-DEMO-01",
        capatazId = "CAP-1"
    )
    private val asistencia = Asistencia(
        id = "A-1",
        workerId = "OBR-1",
        siteId = "FAENA-DEMO-01",
        timestampMillis = 1793865600000,
        type = Asistencia.TYPE_CHECK_IN,
        latitude = -33.35,
        longitude = -70.52,
        accuracyMeters = 5f,
        beaconId = "BEACON-01",
        rssi = -60,
        mockSignal = false
    )
    private val solicitud = SolicitudHoraExtra(
        approvalId = "OT-1",
        workerId = "OBR-1",
        siteId = "FAENA-DEMO-01",
        dateMillis = 1793836800000,
        authorizedStartMillis = 1793901600000,
        authorizedEndMillis = 1793908800000,
        approverRole = "ADMIN",
        approverId = "ADM-1",
        reason = "Cierre de turno"
    )

    @Before
    fun preparar() {
        val contexto: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        remoto = mockk()
        repositorio = RepositorioConCache(remoto, db)
    }

    @After
    fun cerrar() {
        db.close()
    }

    @Test
    fun `una lectura exitosa guarda todo en room y no usa cache`() = runTest {
        coEvery { remoto.obtenerFaena("FAENA-DEMO-01") } returns faena
        coEvery { remoto.listarAsistencias("FAENA-DEMO-01", null) } returns listOf(asistencia)
        coEvery { remoto.listarSolicitudes("FAENA-DEMO-01", null) } returns listOf(solicitud)
        coEvery { remoto.listarUsuarios(null, null) } returns listOf(capataz, obrero)
        coEvery { remoto.listarCuadrilla("CAP-1") } returns listOf(obrero)

        assertEquals(faena, repositorio.obtenerFaena("FAENA-DEMO-01"))
        assertEquals(listOf(asistencia), repositorio.listarAsistencias("FAENA-DEMO-01", null))
        assertEquals(listOf(solicitud), repositorio.listarSolicitudes("FAENA-DEMO-01", null))
        assertEquals(2, repositorio.listarUsuarios().size)
        assertEquals(listOf(obrero), repositorio.listarCuadrilla("CAP-1"))

        assertFalse(repositorio.usandoCache.value)
        assertEquals(faena, db.faenaDao().obtener("FAENA-DEMO-01")?.aDominio())
        assertEquals(1, db.asistenciaDao().listar(null, null).size)
        assertEquals(1, db.solicitudDao().listar(null, null).size)
        assertEquals(2, db.usuarioDao().listar().size)
    }

    @Test
    fun `si falla la red devuelve la cache y avisa`() = runTest {
        coEvery { remoto.obtenerFaena(any()) } returns faena
        coEvery { remoto.listarAsistencias(any(), any()) } returns listOf(asistencia)
        coEvery { remoto.listarSolicitudes(any(), any()) } returns listOf(solicitud)
        coEvery { remoto.listarUsuarios(any(), any()) } returns listOf(capataz, obrero)
        coEvery { remoto.listarCuadrilla(any()) } returns listOf(obrero)

        repositorio.obtenerFaena("FAENA-DEMO-01")
        repositorio.listarAsistencias("FAENA-DEMO-01", null)
        repositorio.listarSolicitudes("FAENA-DEMO-01", null)
        repositorio.listarUsuarios()
        repositorio.listarCuadrilla("CAP-1")

        coEvery { remoto.obtenerFaena(any()) } throws IOException("sin red")
        coEvery { remoto.listarAsistencias(any(), any()) } throws IOException("sin red")
        coEvery { remoto.listarSolicitudes(any(), any()) } throws IOException("sin red")
        coEvery { remoto.listarUsuarios(any(), any()) } throws IOException("sin red")
        coEvery { remoto.listarCuadrilla(any()) } throws IOException("sin red")

        assertEquals(faena, repositorio.obtenerFaena("FAENA-DEMO-01"))
        assertTrue(repositorio.usandoCache.value)
        assertEquals(listOf(asistencia), repositorio.listarAsistencias("FAENA-DEMO-01", null))
        assertEquals(listOf(solicitud), repositorio.listarSolicitudes("FAENA-DEMO-01", null))
        assertEquals(2, repositorio.listarUsuarios().size)
        assertEquals(1, repositorio.listarUsuarios(Rol.OBRERO).size)
        assertEquals(1, repositorio.listarUsuarios(null, "CAP-1").size)
        assertEquals(listOf(obrero), repositorio.listarCuadrilla("CAP-1"))
    }

    @Test
    fun `sin cache previa una faena inexistente devuelve null`() = runTest {
        coEvery { remoto.obtenerFaena(any()) } throws IOException("sin red")

        assertNull(repositorio.obtenerFaena("FAENA-X"))
        assertTrue(repositorio.usandoCache.value)
        assertTrue(repositorio.leyoDeCache())
        assertFalse(remoto.leyoDeCache())
    }

    @Test
    fun `las escrituras actualizan la cache local`() = runTest {
        coEvery { remoto.guardarFaena(any()) } returns faena
        coEvery { remoto.guardarAsistencia(any()) } returns asistencia
        coEvery { remoto.crearSolicitud(any()) } returns solicitud
        coEvery { remoto.decidirSolicitud(any(), any(), any(), any()) } returns solicitud.copy(
            status = SolicitudHoraExtra.APROBADA
        )
        coEvery { remoto.crearUsuario(any()) } returns obrero
        coEvery { remoto.actualizarUsuario(any(), any()) } returns obrero
        coEvery { remoto.desactivarUsuario(any()) } returns Unit

        repositorio.guardarFaena(faena)
        repositorio.guardarAsistencia(asistencia)
        repositorio.crearSolicitud(solicitud)
        repositorio.decidirSolicitud("OT-1", "APROBADA", "ADM-1", "ok")
        repositorio.crearUsuario(NuevoUsuario("Camila", "camila@smartvolt.cl", "clave123", "OBRERO", "CAP-1"))
        repositorio.actualizarUsuario("OBR-1", ActualizarUsuario("Camila", "camila@smartvolt.cl", "OBRERO", "CAP-1", true))
        repositorio.desactivarUsuario("OBR-1")

        assertEquals(faena, db.faenaDao().obtener("FAENA-DEMO-01")?.aDominio())
        assertEquals(1, db.asistenciaDao().listar(null, null).size)
        assertEquals("APROBADA", db.solicitudDao().listar(null, null).first().status)
        assertFalse(db.usuarioDao().listar().first().activo)
        assertFalse(repositorio.usandoCache.value)
        coVerify(exactly = 1) { remoto.guardarFaena(faena) }
    }

    @Test
    fun `si la escritura remota falla no toca la cache`() = runTest {
        coEvery { remoto.guardarFaena(any()) } throws IOException("sin red")

        try {
            repositorio.guardarFaena(faena)
        } catch (_: IOException) {
            // esperado: la escritura no se puede completar sin red
        }

        assertNull(db.faenaDao().obtener("FAENA-DEMO-01"))
    }

    @Test
    fun `listar asistencias por worker usa el filtro local`() = runTest {
        coEvery { remoto.listarAsistencias(any(), any()) } returns listOf(
            asistencia,
            asistencia.copy(id = "A-2", workerId = "OBR-2")
        )
        repositorio.listarAsistencias(null, null)

        coEvery { remoto.listarAsistencias(any(), any()) } throws IOException("sin red")

        assertEquals(1, repositorio.listarAsistencias(null, "OBR-1").size)
        assertEquals(1, repositorio.listarAsistencias("FAENA-DEMO-01", "OBR-2").size)
    }

    @Test
    fun `limpiar cache borra todos los datos de room`() = runTest {
        coEvery { remoto.obtenerFaena(any()) } returns faena
        coEvery { remoto.listarAsistencias(any(), any()) } returns listOf(asistencia)
        coEvery { remoto.listarSolicitudes(any(), any()) } returns listOf(solicitud)
        coEvery { remoto.listarUsuarios(any(), any()) } returns listOf(capataz, obrero)
        repositorio.obtenerFaena("FAENA-DEMO-01")
        repositorio.listarAsistencias("FAENA-DEMO-01", null)
        repositorio.listarSolicitudes("FAENA-DEMO-01", null)
        repositorio.listarUsuarios()

        repositorio.limpiarCache()

        assertNull(db.faenaDao().obtener("FAENA-DEMO-01"))
        assertTrue(db.asistenciaDao().listar(null, null).isEmpty())
        assertTrue(db.solicitudDao().listar(null, null).isEmpty())
        assertTrue(db.usuarioDao().listar().isEmpty())
    }

    @Test
    fun `un 401 o 403 no cae a la cache`() = runTest {
        coEvery { remoto.obtenerFaena(any()) } returns faena
        repositorio.obtenerFaena("FAENA-DEMO-01")

        listOf(401, 403).forEach { codigo ->
            val error = HttpException(Response.error<Any>(codigo, "{}".toResponseBody()))
            coEvery { remoto.obtenerFaena(any()) } throws error
            try {
                repositorio.obtenerFaena("FAENA-DEMO-01")
                fail("Debía propagar el error $codigo")
            } catch (esperado: HttpException) {
                assertEquals(codigo, esperado.code())
            }
            assertFalse(repositorio.usandoCache.value)
        }
    }

    @Test
    fun `una lista remota reemplaza la copia anterior`() = runTest {
        coEvery { remoto.listarAsistencias(any(), any()) } returns listOf(
            asistencia,
            asistencia.copy(id = "A-2")
        )
        repositorio.listarAsistencias("FAENA-DEMO-01", null)
        assertEquals(2, db.asistenciaDao().listar(null, null).size)

        // El servidor ya no devuelve A-2: no debe quedar en la caché.
        coEvery { remoto.listarAsistencias(any(), any()) } returns listOf(asistencia)
        repositorio.listarAsistencias("FAENA-DEMO-01", null)

        assertEquals(1, db.asistenciaDao().listar(null, null).size)
    }
}
