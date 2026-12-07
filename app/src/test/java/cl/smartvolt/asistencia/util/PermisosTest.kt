package cl.smartvolt.asistencia.util

import android.Manifest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// En Android 12+ el escaneo necesita SCAN y consultar el adaptador necesita
// CONNECT. Sin CONNECT, adapter.isEnabled() lanza SecurityException.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermisosTest {

    @Test
    fun `android 12 pide scan y connect`() {
        val permisos = Permisos.permisosPresencia()

        assertTrue(permisos.contains(Manifest.permission.BLUETOOTH_SCAN))
        assertTrue(permisos.contains(Manifest.permission.BLUETOOTH_CONNECT))
        assertTrue(permisos.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertFalse(permisos.contains(Manifest.permission.BLUETOOTH))
    }
}
