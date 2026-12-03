package cl.smartvolt.asistencia.util

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Pruebas de la lectura de ubicación con el LocationManager simulado.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UbicacionTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager: LocationManager =
        app.getSystemService(android.content.Context.LOCATION_SERVICE) as LocationManager

    @Test
    fun `sin permiso devuelve SIN_PERMISO`() = runTest {
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)

        val resultado = Ubicacion(app).obtener()

        assertEquals(EstadoUbicacion.SIN_PERMISO, resultado.estado)
        assertNull(resultado.latitude)
    }

    @Test
    fun `con permiso pero gps apagado devuelve UBICACION_APAGADA`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setLocationEnabled(false)

        val resultado = Ubicacion(app).obtener()

        assertEquals(EstadoUbicacion.UBICACION_APAGADA, resultado.estado)
        assertFalse(Ubicacion(app).estaActiva())
    }

    @Test
    fun `sin proveedores activos devuelve NO_DISPONIBLE`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        shadowOf(manager).setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)

        assertEquals(EstadoUbicacion.NO_DISPONIBLE, Ubicacion(app).obtener().estado)
    }

    @Test
    fun `usa la ultima ubicacion conocida si es reciente`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val location = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -33.35
            longitude = -70.52
            accuracy = 5f
            time = System.currentTimeMillis()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) isMock = false
        }
        shadowOf(manager).setLastKnownLocation(LocationManager.GPS_PROVIDER, location)

        val resultado = Ubicacion(app).obtener()

        assertEquals(EstadoUbicacion.LISTA, resultado.estado)
        assertEquals(-33.35, resultado.latitude ?: 0.0, 0.0001)
        assertEquals(-70.52, resultado.longitude ?: 0.0, 0.0001)
        assertEquals(5f, resultado.accuracyMeters ?: 0f, 0.001f)
        assertFalse(resultado.simulada)
    }

    @Test
    fun `una ultima ubicacion vieja no se usa`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val vieja = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -33.35
            longitude = -70.52
            time = System.currentTimeMillis() - 10 * 60 * 1000
        }
        shadowOf(manager).setLastKnownLocation(LocationManager.GPS_PROVIDER, vieja)

        val resultado = Ubicacion(app).obtener()

        assertEquals(EstadoUbicacion.TIEMPO_AGOTADO, resultado.estado)
    }

    @Test
    fun `sin LocationManager devuelve NO_DISPONIBLE`() = runTest {
        val contexto = io.mockk.mockk<android.content.Context>()
        io.mockk.every { contexto.getSystemService(android.content.Context.LOCATION_SERVICE) } returns null

        val resultado = Ubicacion(contexto).obtener()

        assertEquals(EstadoUbicacion.NO_DISPONIBLE, resultado.estado)
        assertFalse(Ubicacion(contexto).estaActiva())
    }

    @Test
    fun `con permiso la ubicacion esta disponible`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)

        assertTrue(Ubicacion(app).tienePermiso())
    }

    @Test
    fun `una ubicacion simulada se marca como tal`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val location = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -33.35
            longitude = -70.52
            time = System.currentTimeMillis()
            isMock = true
        }
        shadowOf(manager).setLastKnownLocation(LocationManager.GPS_PROVIDER, location)

        val resultado = Ubicacion(app).obtener()

        assertEquals(EstadoUbicacion.LISTA, resultado.estado)
        assertTrue(resultado.simulada)
    }

    @Test
    fun `sin precision la lectura no inventa exactitud`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val location = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -33.35
            longitude = -70.52
            time = System.currentTimeMillis()
            removeAccuracy()
        }
        shadowOf(manager).setLastKnownLocation(LocationManager.GPS_PROVIDER, location)

        val resultado = Ubicacion(app).obtener()

        assertEquals(EstadoUbicacion.LISTA, resultado.estado)
        assertNull(resultado.accuracyMeters)
    }

    @Test
    fun `una ubicacion con fecha futura se descarta`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val location = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -33.35
            longitude = -70.52
            time = System.currentTimeMillis() + 10 * 60 * 1000
        }
        shadowOf(manager).setLastKnownLocation(LocationManager.GPS_PROVIDER, location)

        assertEquals(EstadoUbicacion.TIEMPO_AGOTADO, Ubicacion(app).obtener().estado)
    }

    @Test
    @Config(sdk = [30])
    fun `en android 11 la ubicacion activa se calcula por proveedores`() {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)

        assertTrue(Ubicacion(app).estaActiva())
    }

    @Test
    @Config(sdk = [30])
    fun `en android 11 se lee la marca legacy de ubicacion falsa`() = runTest {
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val location = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -33.35
            longitude = -70.52
            time = System.currentTimeMillis()
        }
        shadowOf(manager).setLastKnownLocation(LocationManager.GPS_PROVIDER, location)

        val resultado = Ubicacion(app).obtener()

        assertEquals(EstadoUbicacion.LISTA, resultado.estado)
        assertFalse(resultado.simulada)
    }

    @Test
    fun `si el proveedor lanza error la lectura devuelve ERROR`() = runTest {
        val contexto = io.mockk.mockk<android.content.Context>()
        val servicio = io.mockk.mockk<LocationManager>()
        io.mockk.every {
            contexto.getSystemService(android.content.Context.LOCATION_SERVICE)
        } returns servicio
        io.mockk.every { contexto.checkPermission(any(), any(), any()) } returns
            android.content.pm.PackageManager.PERMISSION_GRANTED
        io.mockk.every { servicio.isLocationEnabled } returns true
        io.mockk.every { servicio.isProviderEnabled(any()) } returns true
        io.mockk.every {
            servicio.requestLocationUpdates(
                any<String>(),
                any<Long>(),
                any<Float>(),
                any<android.location.LocationListener>(),
                any<android.os.Looper>()
            )
        } throws SecurityException("sin acceso")

        val resultado = Ubicacion(contexto).obtener()

        assertEquals(EstadoUbicacion.ERROR, resultado.estado)
    }
}
