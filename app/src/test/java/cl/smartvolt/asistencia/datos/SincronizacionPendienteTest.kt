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

// Una marca nace PENDIENTE en Room y solo pasa a SINCRONIZADA si el backend
// confirma el lote. Un fallo de red nunca borra la marca.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SincronizacionPendienteTest {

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
    fun `guardar una marca la deja pendiente y la sincronizacion la marca`() = runTest {
        SemillaLocal.sembrar(db)
        val api = ApiFalsa()
        val encolados = AtomicInteger()
        val repositorio = repositorio(api, encolados)

        repositorio.guardarAsistencia(marcaDePrueba("A-1"))

        assertEquals(1, encolados.get())
        assertEquals(Asistencia.PENDING_SYNC, repositorio.ultimaAsistencia()?.syncState)
        assertEquals(1, repositorio.contarPendientes())

        val resultado = repositorio.sincronizarPendientes()

        assertTrue(resultado.exito)
        assertEquals(1, resultado.enviadas)
        assertEquals(0, resultado.pendientes)
        assertEquals(Asistencia.SYNCED, repositorio.ultimaAsistencia()?.syncState)
        assertEquals(1, api.marcasRecibidas)
        // El backend recibe la marca ya confirmada, no la copia PENDIENTE.
        assertEquals(Asistencia.SYNCED, api.estadoMarcaRecibido)
        // Los tres perfiles saneados viajan antes que las marcas.
        assertEquals(3, api.usuariosRecibidos)
        assertEquals("usuarios", api.orden.first())
    }

    @Test
    fun `si el backend falla la marca sigue pendiente y se reintenta`() = runTest {
        SemillaLocal.sembrar(db)
        val api = ApiFalsa(falla = true)
        val repositorio = repositorio(api, AtomicInteger())

        repositorio.guardarAsistencia(marcaDePrueba("A-2"))
        val fallo = repositorio.sincronizarPendientes()

        assertFalse(fallo.exito)
        assertEquals(1, fallo.pendientes)
        assertEquals(Asistencia.PENDING_SYNC, repositorio.ultimaAsistencia()?.syncState)

        // Cuando vuelve la red, el siguiente intento sincroniza el lote pendiente.
        api.falla = false
        val reintento = repositorio.sincronizarPendientes()

        assertTrue(reintento.exito)
        assertEquals(Asistencia.SYNCED, repositorio.ultimaAsistencia()?.syncState)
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

    private suspend fun RepositorioOffline.ultimaAsistencia(): Asistencia? =
        listarAsistencias(siteId = null, workerId = null).firstOrNull()

    private fun marcaDePrueba(id: String): Asistencia = Asistencia(
        id = id,
        workerId = "OBR-001",
        siteId = "FAENA-DEMO-01",
        timestampMillis = System.currentTimeMillis(),
        type = Asistencia.TYPE_CHECK_IN,
        latitude = -33.35,
        longitude = -70.52
    )

    private class ApiFalsa(var falla: Boolean = false) : ApiService {
        var marcasRecibidas = 0
        var solicitudesRecibidas = 0
        var usuariosRecibidos = 0
        var estadoMarcaRecibido: String? = null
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
            marcasRecibidas += marcas.size
            estadoMarcaRecibido = marcas.firstOrNull()?.syncState
            return Recibidas(marcas.size)
        }

        override suspend fun sincronizarIntentos(intentos: List<IntentoAsistencia>): Recibidas {
            if (falla) throw IOException("sin red")
            orden.add("intentos")
            return Recibidas(intentos.size)
        }

        override suspend fun sincronizarSolicitudes(
            solicitudes: List<SolicitudHoraExtra>
        ): Recibidas {
            if (falla) throw IOException("sin red")
            orden.add("solicitudes")
            solicitudesRecibidas += solicitudes.size
            return Recibidas(solicitudes.size)
        }

        override suspend fun subirFaena(faena: Faena): Faena {
            if (falla) throw IOException("sin red")
            return faena
        }
    }
}
