package cl.smartvolt.asistencia.util

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Pruebas de las notificaciones locales de entrada y salida.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificacionTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun manager(): NotificationManager =
        app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Test
    fun `sin permiso de notificaciones no se muestra el aviso`() {
        val notificacion = Notificacion(app)

        notificacion.avisarEntrada()

        assertEquals(0, shadowOf(manager()).size())
    }

    @Test
    fun `con permiso se muestra el aviso de entrada y salida`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificacion = Notificacion(app)

        notificacion.avisarEntrada()
        notificacion.avisarSalida()

        assertEquals(1, shadowOf(manager()).size())
        assertEquals(
            "Salida registrada",
            shadowOf(manager()).allNotifications.first().extras
                .getCharSequence("android.title")
        )
    }

    @Test
    @Config(sdk = [30])
    fun `en android 11 no se exige permiso de notificaciones`() {
        val notificacion = Notificacion(app)

        notificacion.avisarEntrada()

        assertEquals(1, shadowOf(manager()).size())
    }
}
