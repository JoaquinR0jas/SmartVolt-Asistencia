package cl.smartvolt.asistencia.datos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.api.ApiService
import cl.smartvolt.asistencia.datos.api.EstadoSalud
import cl.smartvolt.asistencia.datos.api.Recibidas
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.repositorio.RepositorioOffline
import cl.smartvolt.asistencia.datos.local.SemillaLocal
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.IntentoAsistencia
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.UsuarioSaneado
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Un intento fallido nace PENDIENTE en Room y solo pasa a SINCRONIZADA si el
// backend confirma el lote. El intento conserva motivo, coordenadas y baliza.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IntentoAsistenciaTest {

    private lateinit var db: AppDatabase

    @Before
    fun prepararBase() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun cerrarBase() {
        db.close()
    }

    @Test
    fun `guardar un intento lo deja pendiente y la sincronizacion lo marca`() = runTest {
        SemillaLocal.sembrar(db)
        val api = ApiFalsa()
        val encolados = AtomicInteger()
        val repositorio = repositorio(api, encolados)

        repositorio.guardarIntento(intentoDePrueba("I-1"))

        assertEquals(1, encolados.get())
        val pendiente = repositorio.listarIntentos(siteId = null, workerId = null).single()
        assertEquals(IntentoAsistencia.PENDING_SYNC, pendiente.syncState)
        assertEquals("Fuera de la geocerca", pendiente.reason)
        assertEquals(1, repositorio.contarPendientes())

        val resultado = repositorio.sincronizarPendientes()

        assertTrue(resultado.exito)
        assertEquals(1, resultado.enviadas)
        assertEquals(0, resultado.pendientes)
        assertEquals(IntentoAsistencia.SYNCED, repositorio.ultimoIntento()?.syncState)
        assertEquals(1, api.intentosRecibidos)
        // Los usuarios saneados viajan antes que los intentos.
        assertEquals(3, api.usuariosRecibidos)
        assertEquals("usuarios", api.orden.first())
        assertEquals("intentos", api.orden[1])
    }

    @Test
    fun `si el backend falla el intento sigue pendiente y se reintenta`() = runTest {
        SemillaLocal.sembrar(db)
        val api = ApiFalsa(falla = true)
        val repositorio = repositorio(api, AtomicInteger())

        repositorio.guardarIntento(intentoDePrueba("I-2"))
        val fallo = repositorio.sincronizarPendientes()

        assertFalse(fallo.exito)
        assertEquals(1, fallo.pendientes)
        assertEquals(IntentoAsistencia.PENDING_SYNC, repositorio.ultimoIntento()?.syncState)

        api.falla = false
        val reintento = repositorio.sincronizarPendientes()

        assertTrue(reintento.exito)
        assertEquals(IntentoAsistencia.SYNCED, repositorio.ultimoIntento()?.syncState)
        assertEquals(0, repositorio.contarPendientes())
    }

    private fun repositorio(
        api: ApiService,
        encolados: AtomicInteger
    ): RepositorioOffline = RepositorioOffline(
        db = db,
        api = { api },
        encolarSync = { encolados.incrementAndGet() },
        asegurarSemilla = { SemillaLocal.sembrar(db) },
        servidorConfigurado = { true }
    )

    private suspend fun RepositorioOffline.ultimoIntento(): IntentoAsistencia? =
        listarIntentos(siteId = null, workerId = null).firstOrNull()

    private fun intentoDePrueba(id: String): IntentoAsistencia = IntentoAsistencia(
        id = id,
        workerId = "OBR-001",
        siteId = "FAENA-DEMO-01",
        timestampMillis = System.currentTimeMillis(),
        type = Asistencia.TYPE_CHECK_IN,
        reason = "Fuera de la geocerca",
        latitude = -33.40,
        longitude = -70.60,
        accuracyMeters = 8.5f,
        beaconId = "BEACON-01"
    )

    private class ApiFalsa(var falla: Boolean = false) : ApiService {
        var intentosRecibidos = 0
        var usuariosRecibidos = 0
        val orden = mutableListOf<String>()

        override suspend fun salud(): EstadoSalud = EstadoSalud("ok")

        override suspend fun sincronizarUsuarios(usuarios: List<UsuarioSaneado>): Recibidas {
            if (falla) throw IOException("sin red")
            orden.add("usuarios")
            usuariosRecibidos += usuarios.size
            return Recibidas(usuarios.size)
        }

        override suspend fun obtenerFaena(siteId: String): Faena = Faena(
            siteId = siteId,
            name = "Faena Andes",
            address = "Camino a Farellones km 12",
            latitude = -33.35,
            longitude = -70.52,
            radiusMeters = 300
        )

        override suspend fun sincronizarMarcas(marcas: List<Asistencia>): Recibidas {
            if (falla) throw IOException("sin red")
            orden.add("marcas")
            return Recibidas(marcas.size)
        }

        override suspend fun sincronizarIntentos(intentos: List<IntentoAsistencia>): Recibidas {
            if (falla) throw IOException("sin red")
            orden.add("intentos")
            intentosRecibidos += intentos.size
            return Recibidas(intentos.size)
        }

        override suspend fun sincronizarSolicitudes(
            solicitudes: List<SolicitudHoraExtra>
        ): Recibidas {
            if (falla) throw IOException("sin red")
            orden.add("solicitudes")
            return Recibidas(solicitudes.size)
        }

        override suspend fun subirFaena(faena: Faena): Faena {
            if (falla) throw IOException("sin red")
            return faena
        }
    }
}
