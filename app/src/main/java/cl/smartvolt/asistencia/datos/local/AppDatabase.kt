package cl.smartvolt.asistencia.datos.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Base de datos local de la app. Se usa como caché: si el backend responde se
// actualiza, y si la red falla se lee desde acá. El archivo es smartvolt_cache.db.
@Database(
    entities = [FaenaLocal::class, AsistenciaLocal::class, SolicitudLocal::class, UsuarioLocal::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun faenaDao(): FaenaDao
    abstract fun asistenciaDao(): AsistenciaDao
    abstract fun solicitudDao(): SolicitudDao
    abstract fun usuarioDao(): UsuarioDao

    companion object {
        const val NOMBRE = "smartvolt_cache.db"

        // Crea la base local. En las pruebas se reemplaza por una en memoria.
        fun crear(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            NOMBRE
        ).fallbackToDestructiveMigration().build()
    }
}
