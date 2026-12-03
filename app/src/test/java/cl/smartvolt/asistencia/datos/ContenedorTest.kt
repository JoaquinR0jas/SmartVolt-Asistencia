package cl.smartvolt.asistencia.datos

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Prueba de armado del contenedor con contexto Android.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContenedorTest {

    @Test
    fun `iniciar prepara el repositorio con cache y los clientes`() {
        val app: Application = ApplicationProvider.getApplicationContext()

        Contenedor.iniciar(app)

        assertNotNull(Contenedor.apiService)
        assertNotNull(Contenedor.auth)
        assertNotNull(Contenedor.clima)
        assertNotNull(Contenedor.repositorio)
        org.junit.Assert.assertTrue(Contenedor.repositorio is RepositorioConCache)
    }
}
