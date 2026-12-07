package cl.smartvolt.asistencia.datos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cl.smartvolt.asistencia.datos.local.AppDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// La actualización 2 → 3 solo agrega intentos_asistencia; las marcas que
// estaban pendientes en la versión anterior deben sobrevivir.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigracionRoomTest {

    private lateinit var contexto: Context
    private val nombre = "migracion_2_3_test.db"

    @Before
    fun preparar() {
        contexto = ApplicationProvider.getApplicationContext()
        contexto.deleteDatabase(nombre)
    }

    @After
    fun limpiar() {
        contexto.deleteDatabase(nombre)
    }

    @Test
    fun `conserva las marcas de la version 2 al abrir la version 3`() = runTest {
        crearBaseVersion2()

        val version3 = Room.databaseBuilder(contexto, AppDatabase::class.java, nombre)
            .addMigrations(AppDatabase.MIGRACION_2_3)
            .allowMainThreadQueries()
            .build()

        val marcas = version3.asistenciaDao().listar(null, null)
        assertEquals(1, marcas.size)
        assertEquals("A-1", marcas.single().id)
        assertEquals("PENDIENTE", marcas.single().syncState)
        assertEquals(0, version3.intentoAsistenciaDao().contar())

        version3.close()
    }

    // Crea a mano el esquema exacto de la versión 2 (sin intentos_asistencia).
    private fun crearBaseVersion2() {
        val archivo = contexto.getDatabasePath(nombre)
        archivo.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(archivo, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `faenas` (`siteId` TEXT NOT NULL, " +
                    "`name` TEXT NOT NULL, `address` TEXT NOT NULL, `latitude` REAL NOT NULL, " +
                    "`longitude` REAL NOT NULL, `radiusMeters` INTEGER NOT NULL, " +
                    "`perimeterVersion` INTEGER NOT NULL, `active` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`siteId`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `asistencias` (`id` TEXT NOT NULL, " +
                    "`workerId` TEXT NOT NULL, `siteId` TEXT NOT NULL, " +
                    "`timestampMillis` INTEGER NOT NULL, `type` TEXT NOT NULL, " +
                    "`latitude` REAL, `longitude` REAL, `accuracyMeters` REAL, " +
                    "`beaconId` TEXT, `rssi` INTEGER, `mockSignal` INTEGER NOT NULL, " +
                    "`syncState` TEXT NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `solicitudes` (`approvalId` TEXT NOT NULL, " +
                    "`workerId` TEXT NOT NULL, `siteId` TEXT NOT NULL, " +
                    "`dateMillis` INTEGER NOT NULL, `authorizedStartMillis` INTEGER NOT NULL, " +
                    "`authorizedEndMillis` INTEGER NOT NULL, `approverRole` TEXT NOT NULL, " +
                    "`approverId` TEXT NOT NULL, `status` TEXT NOT NULL, `reason` TEXT, " +
                    "`decisionNote` TEXT, `createdAtMillis` INTEGER NOT NULL, " +
                    "`syncState` TEXT NOT NULL, PRIMARY KEY(`approvalId`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `usuarios` (`id` TEXT NOT NULL, " +
                    "`nombre` TEXT NOT NULL, `correo` TEXT NOT NULL, `claveHash` TEXT NOT NULL, " +
                    "`rol` TEXT NOT NULL, `faenaId` TEXT NOT NULL, `capatazId` TEXT, " +
                    "`activo` INTEGER NOT NULL, `creadoMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_usuarios_correo` " +
                    "ON `usuarios` (`correo`)"
            )
            db.execSQL(
                "INSERT INTO asistencias " +
                    "(id, workerId, siteId, timestampMillis, type, latitude, longitude, " +
                    "accuracyMeters, beaconId, rssi, mockSignal, syncState) " +
                    "VALUES ('A-1', 'OBR-001', 'FAENA-DEMO-01', 1790000000000, 'CHECK_IN', " +
                    "-33.35, -70.52, 8.0, 'BEACON-01', -60, 0, 'PENDIENTE')"
            )
            db.version = 2
        } finally {
            db.close()
        }
    }
}
