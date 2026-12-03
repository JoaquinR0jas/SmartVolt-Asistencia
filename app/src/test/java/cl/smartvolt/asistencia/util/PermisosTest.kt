package cl.smartvolt.asistencia.util

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Pruebas de permisos con Robolectric.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermisosTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun `sin permisos la ubicacion no esta concedida`() {
        assertFalse(Permisos.ubicacionConcedida(app))
        assertFalse(Permisos.estaConcedido(app, Manifest.permission.ACCESS_FINE_LOCATION))
    }

    @Test
    fun `con permiso fino la ubicacion esta concedida`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)

        assertTrue(Permisos.ubicacionConcedida(app))
        assertTrue(Permisos.estaConcedido(app, Manifest.permission.ACCESS_FINE_LOCATION))
    }

    @Test
    fun `con permiso aproximado tambien esta concedida`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)

        assertTrue(Permisos.ubicacionConcedida(app))
    }

    @Test
    fun `todosConcedidos exige la lista completa`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val permisos = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        assertFalse(Permisos.todosConcedidos(app, permisos))

        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertTrue(Permisos.todosConcedidos(app, permisos))
    }

    @Test
    fun `permisosPresencia incluye bluetooth scan en android 12 o mas`() {
        val permisos = Permisos.permisosPresencia().toList()

        assertTrue(permisos.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertTrue(permisos.contains(Manifest.permission.ACCESS_COARSE_LOCATION))
        assertTrue(permisos.contains(Manifest.permission.BLUETOOTH_SCAN))
        assertEquals(3, permisos.size)
    }

    @Test
    @Config(sdk = [30])
    fun `en android 11 los permisos de presencia son solo ubicacion`() {
        val permisos = Permisos.permisosPresencia().toList()

        assertEquals(2, permisos.size)
        assertFalse(permisos.contains(Manifest.permission.BLUETOOTH_SCAN))
        assertNull(Permisos.permisoNotificaciones())
    }

    @Test
    fun `en android 13 se pide permiso de notificaciones`() {
        assertEquals(
            Manifest.permission.POST_NOTIFICATIONS,
            Permisos.permisoNotificaciones()
        )
    }
}
