package cl.smartvolt.asistencia.datos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.local.SemillaLocal
import cl.smartvolt.asistencia.util.Claves
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// La semilla crea solo los tres perfiles y la faena, sin marcas de ejemplo.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SemillaLocalTest {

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
    fun `siembra tres perfiles y una faena sin marcas`() = runTest {
        SemillaLocal.sembrar(db)

        assertEquals(3, db.usuarioDao().contar())
        assertEquals(
            "joaq.rojasl@duocuc.cl",
            db.usuarioDao().buscarPorCorreo("joaq.rojasl@duocuc.cl")?.correo
        )
        assertEquals("FAENA-DEMO-01", db.faenaDao().obtenerActiva()?.siteId)
        assertEquals(300, db.faenaDao().obtenerActiva()?.radiusMeters)
        assertEquals(0, db.asistenciaDao().contar())
        assertEquals(0, db.solicitudDao().contar())

        // La clave no se guarda escrita: queda como hash PBKDF2 verificable.
        val admin = db.usuarioDao().buscarPorCorreo("joaq.rojasl@duocuc.cl")!!
        assertNotEquals("admin1234", admin.claveHash)
        assertTrue(Claves.verificar("admin1234", admin.claveHash))
        assertTrue(admin.claveHash.startsWith("pbkdf2$"))
    }

    @Test
    fun `no duplica usuarios al sembrar dos veces`() = runTest {
        SemillaLocal.sembrar(db)
        SemillaLocal.sembrar(db)

        assertEquals(3, db.usuarioDao().contar())
        assertEquals(1, db.faenaDao().contar())
    }
}
