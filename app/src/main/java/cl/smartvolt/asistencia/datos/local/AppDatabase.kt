package cl.smartvolt.asistencia.datos.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Base de datos local de la app. Room es la fuente principal: usuarios, faena,
// marcas y solicitudes se leen y escriben acá aunque el backend no exista.
@Database(
    entities = [
        FaenaLocal::class,
        AsistenciaLocal::class,
        IntentoAsistenciaLocal::class,
        SolicitudLocal::class,
        UsuarioLocal::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun faenaDao(): FaenaDao
    abstract fun asistenciaDao(): AsistenciaDao
    abstract fun intentoAsistenciaDao(): IntentoAsistenciaDao
    abstract fun solicitudDao(): SolicitudDao
    abstract fun usuarioDao(): UsuarioDao

    companion object {
        const val NOMBRE = "smartvolt_local.db"

        // La versión 3 solo agrega la tabla de intentos fallidos. Se conserva
        // todo lo de la versión 2 (marcas y solicitudes pendientes incluidas)
        // para no perder datos locales al actualizar la app.
        val MIGRACION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `intentos_asistencia` (" +
                        "`id` TEXT NOT NULL, " +
                        "`workerId` TEXT NOT NULL, " +
                        "`siteId` TEXT NOT NULL, " +
                        "`timestampMillis` INTEGER NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`reason` TEXT NOT NULL, " +
                        "`latitude` REAL, " +
                        "`longitude` REAL, " +
                        "`accuracyMeters` REAL, " +
                        "`beaconId` TEXT, " +
                        "`syncState` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        // Crea la base local. En las pruebas se reemplaza por una en memoria.
        // La migración 2→3 conserva los datos; una base anterior a la 2 se
        // recrea y la semilla vuelve a cargar los perfiles.
        fun crear(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            NOMBRE
        )
            .addMigrations(MIGRACION_2_3)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
}
