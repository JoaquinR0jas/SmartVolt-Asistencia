package cl.smartvolt.asistencia.datos.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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

        // Crea la base local. En las pruebas se reemplaza por una en memoria.
        // Al subir de versión se recrea: la semilla vuelve a cargar los perfiles.
        fun crear(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            NOMBRE
        ).fallbackToDestructiveMigration(dropAllTables = true).build()
    }
}
