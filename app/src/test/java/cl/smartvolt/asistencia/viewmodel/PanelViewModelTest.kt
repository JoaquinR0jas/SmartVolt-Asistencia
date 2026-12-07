package cl.smartvolt.asistencia.viewmodel

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.repositorio.RepositorioOffline
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.local.SemillaLocal
import cl.smartvolt.asistencia.datos.local.UsuarioLocal
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.datos.sesion.Sesion
import cl.smartvolt.asistencia.viewmodel.capataz.PanelViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// El panel del capataz muestra toda la faena; los nombres deben resolverse
// también para trabajadores de otra cuadrilla.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PanelViewModelTest {

    private lateinit var db: AppDatabase
    private lateinit var repositorio: RepositorioOffline
    private lateinit var contexto: Context

    @Before
    fun preparar() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        contexto = ApplicationProvider.getApplicationContext()
        Sesion.iniciar(contexto)
        runBlocking {
            db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            SemillaLocal.sembrar(db)
            db.usuarioDao().guardar(
                UsuarioLocal(
                    id = "OBR-002",
                    nombre = "Otra Cuadrilla",
                    correo = "otra@example.cl",
                    claveHash = "pbkdf2\$1\$x\$y",
                    rol = Rol.OBRERO.name,
                    faenaId = "FAENA-DEMO-01",
                    capatazId = "CAP-OTRO",
                    activo = true,
                    creadoMillis = 1
                )
            )
            repositorio = RepositorioOffline(
                db = db,
                api = { error("El panel no debe llamar a la API") },
                asegurarSemilla = { SemillaLocal.sembrar(db) }
            )
            repositorio.guardarAsistencia(
                Asistencia(
                    id = "A-OTRA",
                    workerId = "OBR-002",
                    siteId = "FAENA-DEMO-01",
                    timestampMillis = System.currentTimeMillis(),
                    type = Asistencia.TYPE_CHECK_IN
                )
            )
            Sesion.iniciar(
                Usuario(
                    id = "CAP-001",
                    nombre = "Julian Silva",
                    correo = "capataz@smartvolt.cl",
                    rol = Rol.CAPATAZ,
                    faenaId = "FAENA-DEMO-01"
                )
            )
        }
    }

    @After
    fun limpiar() {
        Sesion.cerrar()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `resuelve el nombre de un trabajador de otra cuadrilla`() = runBlocking {
        val viewModel = PanelViewModel(repositorio)
        withTimeout(5_000) {
            viewModel.uiState.first { !it.cargando }
        }

        assertEquals("Otra Cuadrilla", viewModel.uiState.value.nombres["OBR-002"])
        assertEquals(1, viewModel.uiState.value.totalTrabajadores)
    }
}
