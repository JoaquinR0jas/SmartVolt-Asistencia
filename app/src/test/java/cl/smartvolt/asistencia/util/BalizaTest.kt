package cl.smartvolt.asistencia.util

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanRecord
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import android.util.SparseArray
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import java.nio.ByteBuffer
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Pruebas del escaneo y de la interpretación de anuncios de balizas.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BalizaTest {

    private val contexto = mockk<Context>(relaxed = true)
    private val paquete = mockk<PackageManager>()

    private fun conBluetooth(adapter: BluetoothAdapter?): Baliza {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_DENIED
        return Baliza(contexto)
    }

    private fun adapter(
        encendido: Boolean,
        scanner: android.bluetooth.le.BluetoothLeScanner? = null
    ): BluetoothAdapter {
        val adapter = mockk<BluetoothAdapter>()
        every { adapter.isEnabled } returns encendido
        every { adapter.bluetoothLeScanner } returns scanner
        return adapter
    }

    @Test
    fun `el id visible depende de major y minor`() {
        assertEquals(
            "Sin datos",
            ResultadoBaliza(EstadoBaliza.NO_ENCONTRADA).idVisible
        )
        assertEquals(
            "BEACON-01",
            ResultadoBaliza(EstadoBaliza.ENCONTRADA, beaconId = "BEACON-01").idVisible
        )
        assertEquals(
            "BEACON-01 (1/2)",
            ResultadoBaliza(
                EstadoBaliza.ENCONTRADA,
                beaconId = "BEACON-01",
                major = 1,
                minor = 2
            ).idVisible
        )
    }

    @Test
    fun `sin soporte BLE devuelve NO_SOPORTADA`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns false
        val baliza = Baliza(contexto)

        assertEquals(EstadoBaliza.NO_SOPORTADA, baliza.escanear().estado)
        assertFalse(baliza.soportada())
    }

    @Test
    fun `con bluetooth apagado devuelve BLUETOOTH_APAGADO`() = runTest {
        val baliza = conBluetooth(adapter(encendido = false))

        assertEquals(EstadoBaliza.BLUETOOTH_APAGADO, baliza.escanear().estado)
        assertFalse(baliza.activa())
    }

    @Test
    fun `sin permiso devuelve SIN_PERMISO`() = runTest {
        val baliza = conBluetooth(adapter(encendido = true))

        assertEquals(EstadoBaliza.SIN_PERMISO, baliza.escanear().estado)
        assertTrue(baliza.activa())
    }

    @Test
    fun `sin escaner BLE devuelve ERROR`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_GRANTED
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter(encendido = true, scanner = null)
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager

        assertEquals(EstadoBaliza.ERROR, Baliza(contexto).escanear().estado)
    }

    @Test
    fun `un scan record nulo no es una baliza`() {
        assertNull(Baliza(contexto).interpretarRegistro(null))
    }

    @Test
    fun `reconoce un iBeacon con major y minor`() {
        val uuid = UUID.fromString("6f1b2c3d-4e5f-4a6b-8c9d-0e1f2a3b4c5d")
        val manejador = ByteArray(23)
        manejador[0] = 0x02
        manejador[1] = 0x15
        val buffer = ByteBuffer.wrap(manejador, 2, 16)
        buffer.putLong(uuid.mostSignificantBits)
        buffer.putLong(uuid.leastSignificantBits)
        manejador[18] = 0x00
        manejador[19] = 0x0A
        manejador[20] = 0x00
        manejador[21] = 0x0B
        val datos = SparseArray<ByteArray>().apply { put(Baliza.IBEACON_COMPANY_ID, manejador) }
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns datos
        every { record.serviceData } returns emptyMap()
        every { record.serviceUuids } returns null

        val encontrada = Baliza(contexto).interpretarRegistro(record)

        assertEquals("iBeacon", encontrada?.formato)
        assertEquals(uuid.toString(), encontrada?.id)
        assertEquals(10, encontrada?.major)
        assertEquals(11, encontrada?.minor)
    }

    @Test
    fun `un anuncio de fabricante corto se ignora`() {
        val datos = SparseArray<ByteArray>().apply {
            put(Baliza.IBEACON_COMPANY_ID, ByteArray(10))
        }
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns datos
        every { record.serviceData } returns emptyMap()
        every { record.serviceUuids } returns null

        assertNull(Baliza(contexto).interpretarRegistro(record))
    }

    @Test
    fun `reconoce un Eddystone UID`() {
        val namespace = ByteArray(10) { (it + 1).toByte() }
        val instance = ByteArray(6) { (it + 11).toByte() }
        val servicio = ByteArray(18)
        servicio[0] = 0x00
        namespace.copyInto(servicio, 2)
        instance.copyInto(servicio, 12)
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns null
        every { record.serviceData } returns mapOf(
            ParcelUuid.fromString(Baliza.EDDYSTONE_UUID) to servicio
        )
        every { record.serviceUuids } returns null

        val encontrada = Baliza(contexto).interpretarRegistro(record)

        val hex = { bytes: ByteArray ->
            bytes.joinToString("") { String.format(Locale.ROOT, "%02x", it) }
        }
        assertEquals("Eddystone-UID", encontrada?.formato)
        assertEquals("${hex(namespace)}-${hex(instance)}", encontrada?.id)
    }

    @Test
    fun `reconoce la baliza GATT del laboratorio`() {
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns null
        every { record.serviceData } returns emptyMap()
        every { record.serviceUuids } returns listOf(
            ParcelUuid.fromString(Baliza.UUID_LABORATORIO)
        )

        val encontrada = Baliza(contexto).interpretarRegistro(record)

        assertEquals("GATT", encontrada?.formato)
        assertEquals(Baliza.UUID_LABORATORIO, encontrada?.id)
    }

    @Test
    fun `un escaneo sin balizas termina en NO_ENCONTRADA`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_GRANTED
        val scanner = mockk<BluetoothLeScanner>(relaxed = true)
        every {
            scanner.startScan(any<List<ScanFilter>>(), any<ScanSettings>(), any<ScanCallback>())
        } just runs
        every { scanner.stopScan(any<ScanCallback>()) } just runs
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter(encendido = true, scanner = scanner)
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager

        assertEquals(EstadoBaliza.NO_ENCONTRADA, Baliza(contexto).escanear().estado)
    }

    @Test
    fun `si el escaner falla se informa ERROR`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_GRANTED
        val scanner = mockk<BluetoothLeScanner>(relaxed = true)
        val callback = slot<ScanCallback>()
        every {
            scanner.startScan(
                any<List<ScanFilter>>(),
                any<ScanSettings>(),
                capture(callback)
            )
        } just runs
        every { scanner.stopScan(any<ScanCallback>()) } just runs
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter(encendido = true, scanner = scanner)
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager
        var resultado: ResultadoBaliza? = null

        val trabajo = launch { resultado = Baliza(contexto).escanear() }
        runCurrent()
        callback.captured.onScanFailed(1)
        advanceUntilIdle()

        assertEquals(EstadoBaliza.ERROR, resultado?.estado)
        trabajo.join()
    }

    @Test
    fun `un servicio desconocido no es baliza`() {
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns null
        every { record.serviceData } returns emptyMap()
        every { record.serviceUuids } returns listOf(
            ParcelUuid.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        )

        assertNull(Baliza(contexto).interpretarRegistro(record))
    }

    @Test
    fun `un anuncio iBeacon con prefijo invalido se ignora`() {
        val datos = SparseArray<ByteArray>().apply {
            put(Baliza.IBEACON_COMPANY_ID, ByteArray(23).apply {
                this[0] = 0x01
                this[1] = 0x15
            })
        }
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns datos
        every { record.serviceData } returns emptyMap()
        every { record.serviceUuids } returns null

        assertNull(Baliza(contexto).interpretarRegistro(record))
    }

    @Test
    fun `un iBeacon demasiado corto se ignora`() {
        val datos = SparseArray<ByteArray>().apply {
            put(Baliza.IBEACON_COMPANY_ID, ByteArray(22).apply {
                this[0] = 0x02
                this[1] = 0x15
            })
        }
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns datos
        every { record.serviceData } returns emptyMap()
        every { record.serviceUuids } returns null

        assertNull(Baliza(contexto).interpretarRegistro(record))
    }

    @Test
    fun `un Eddystone corto o con otro frame se ignora`() {
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns null
        every { record.serviceData } returns mapOf(
            ParcelUuid.fromString(Baliza.EDDYSTONE_UUID) to ByteArray(10)
        )
        every { record.serviceUuids } returns null

        assertNull(Baliza(contexto).interpretarRegistro(record))

        val otroFrame = ByteArray(18).apply { this[0] = 0x10 }
        every { record.serviceData } returns mapOf(
            ParcelUuid.fromString(Baliza.EDDYSTONE_UUID) to otroFrame
        )

        assertNull(Baliza(contexto).interpretarRegistro(record))
    }

    @Test
    fun `sin bluetooth manager devuelve NO_SOPORTADA`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns null

        assertEquals(EstadoBaliza.NO_SOPORTADA, Baliza(contexto).escanear().estado)
    }

    @Test
    fun `si startScan lanza SecurityException devuelve SIN_PERMISO`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_GRANTED
        val scanner = mockk<BluetoothLeScanner>(relaxed = true)
        every {
            scanner.startScan(any<List<ScanFilter>>(), any<ScanSettings>(), any<ScanCallback>())
        } throws SecurityException("sin permiso")
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter(encendido = true, scanner = scanner)
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager

        assertEquals(EstadoBaliza.SIN_PERMISO, Baliza(contexto).escanear().estado)
    }

    @Test
    fun `si startScan falla por otra causa devuelve ERROR`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_GRANTED
        val scanner = mockk<BluetoothLeScanner>(relaxed = true)
        every {
            scanner.startScan(any<List<ScanFilter>>(), any<ScanSettings>(), any<ScanCallback>())
        } throws IllegalStateException("falla")
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter(encendido = true, scanner = scanner)
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager

        assertEquals(EstadoBaliza.ERROR, Baliza(contexto).escanear().estado)
    }

    @Test
    fun `un lote de resultados vacio no rompe el escaneo`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_GRANTED
        val scanner = mockk<BluetoothLeScanner>(relaxed = true)
        val callback = slot<ScanCallback>()
        every {
            scanner.startScan(any<List<ScanFilter>>(), any<ScanSettings>(), capture(callback))
        } just runs
        every { scanner.stopScan(any<ScanCallback>()) } just runs
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter(encendido = true, scanner = scanner)
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager
        var resultado: ResultadoBaliza? = null

        launch { resultado = Baliza(contexto).escanear() }
        runCurrent()
        callback.captured.onBatchScanResults(mutableListOf())
        advanceUntilIdle()

        assertEquals(EstadoBaliza.NO_ENCONTRADA, resultado?.estado)
    }

    @Test
    fun `un scan result sin datos de baliza se ignora`() = runTest {
        every { contexto.packageManager } returns paquete
        every { paquete.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) } returns true
        every { contexto.checkPermission(any(), any(), any()) } returns
            PackageManager.PERMISSION_GRANTED
        val scanner = mockk<BluetoothLeScanner>(relaxed = true)
        val callback = slot<ScanCallback>()
        every {
            scanner.startScan(any<List<ScanFilter>>(), any<ScanSettings>(), capture(callback))
        } just runs
        every { scanner.stopScan(any<ScanCallback>()) } just runs
        val manager = mockk<BluetoothManager>()
        every { manager.adapter } returns adapter(encendido = true, scanner = scanner)
        every { contexto.getSystemService(Context.BLUETOOTH_SERVICE) } returns manager
        val record = mockk<ScanRecord>()
        every { record.manufacturerSpecificData } returns null
        every { record.serviceData } returns emptyMap()
        every { record.serviceUuids } returns null
        val scanResult = mockk<ScanResult>(relaxed = true)
        every { scanResult.scanRecord } returns record
        var resultado: ResultadoBaliza? = null

        launch { resultado = Baliza(contexto).escanear() }
        runCurrent()
        callback.captured.onScanResult(0, scanResult)
        advanceUntilIdle()

        assertEquals(EstadoBaliza.NO_ENCONTRADA, resultado?.estado)
    }
}
