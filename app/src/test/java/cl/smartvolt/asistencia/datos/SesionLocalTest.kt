package cl.smartvolt.asistencia.datos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.repositorio.RepositorioOffline
import cl.smartvolt.asistencia.datos.sesion.Sesion
import cl.smartvolt.asistencia.datos.sesion.SesionLocal
import cl.smartvolt.asistencia.datos.local.SemillaLocal
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// La sesión guardada se revalida contra Room: una cuenta desactivada o que ya
// no existe no debe seguir entrando a la app.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SesionLocalTest {

    private lateinit var db: AppDatabase
    private lateinit var repositorio: RepositorioOffline
    private lateinit var contexto: Context

    @Before
    fun preparar() {
        contexto = ApplicationProvider.getApplicationContext()
        Sesion.iniciar(contexto)
        runBlocking {
            db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            SemillaLocal.sembrar(db)
        }
        repositorio = RepositorioOffline(
            db = db,
            api = { error("La sesión no debe llamar a la API") },
            asegurarSemilla = { SemillaLocal.sembrar(db) }
        )
    }

    @After
    fun cerrar() {
        Sesion.cerrar()
        db.close()
    }

    @Test
    fun `refresca nombre y rol desde Room`() = runTest {
        Sesion.iniciar(usuario("OBR-001", Rol.OBRERO))
        val local = db.usuarioDao().buscarPorId("OBR-001")!!
        db.usuarioDao().guardar(local.copy(nombre = "Valentina Actualizada", rol = Rol.CAPATAZ.name))

        val vigente = SesionLocal.refrescar(repositorio)

        assertNotNull(vigente)
        assertEquals("Valentina Actualizada", vigente?.nombre)
        assertEquals(Rol.CAPATAZ, vigente?.rol)
        assertEquals("Valentina Actualizada", Sesion.actual()?.nombre)
    }

    @Test
    fun `una cuenta desactivada cierra la sesion`() = runTest {
        Sesion.iniciar(usuario("OBR-001", Rol.OBRERO))
        repositorio.desactivarUsuario("OBR-001")

        val vigente = SesionLocal.refrescar(repositorio)

        assertNull(vigente)
        assertNull(Sesion.actual())
    }

    @Test
    fun `una cuenta que ya no existe cierra la sesion`() = runTest {
        Sesion.iniciar(usuario("USUARIO-BORRADO", Rol.OBRERO))

        val vigente = SesionLocal.refrescar(repositorio)

        assertNull(vigente)
        assertNull(Sesion.actual())
    }

    private fun usuario(id: String, rol: Rol) = Usuario(
        id = id,
        nombre = "Valentina Vargas",
        correo = "obrero@smartvolt.cl",
        rol = rol,
        faenaId = "FAENA-DEMO-01",
        capatazId = "CAP-001",
        activo = true
    )
}
