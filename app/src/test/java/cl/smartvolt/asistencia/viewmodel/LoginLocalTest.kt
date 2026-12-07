package cl.smartvolt.asistencia.viewmodel

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.repositorio.RepositorioOffline
import cl.smartvolt.asistencia.datos.repositorio.ResultadoAutenticacion
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.local.SemillaLocal
import cl.smartvolt.asistencia.viewmodel.comun.LoginViewModel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// El login local acepta las cuentas sembradas y respeta la baja lógica.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoginLocalTest {

    private lateinit var db: AppDatabase
    private lateinit var repositorio: RepositorioOffline

    @Before
    fun prepararBase() {
        runBlocking {
            val contexto = ApplicationProvider.getApplicationContext<Context>()
            db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            SemillaLocal.sembrar(db)
            repositorio = RepositorioOffline(
                db = db,
                api = { error("El login no debe llamar a la API") },
                asegurarSemilla = { SemillaLocal.sembrar(db) }
            )
        }
    }

    @After
    fun cerrarBase() {
        db.close()
    }

    @Test
    fun `acepta la cuenta sembrada y rechaza una clave incorrecta`() = runTest {
        val exito = repositorio.autenticar("joaq.rojasl@duocuc.cl", "admin1234")
        assertTrue(exito is ResultadoAutenticacion.Exito)
        assertEquals("ADM-001", (exito as ResultadoAutenticacion.Exito).usuario.id)

        val malo = repositorio.autenticar("joaq.rojasl@duocuc.cl", "otra")
        assertEquals(ResultadoAutenticacion.CredencialesInvalidas, malo)
    }

    @Test
    fun `una cuenta desactivada no puede iniciar sesion`() = runTest {
        repositorio.desactivarUsuario("OBR-001")

        val resultado = repositorio.autenticar("obrero@smartvolt.cl", "demo1234")

        assertEquals(ResultadoAutenticacion.CuentaDesactivada, resultado)
    }
}
