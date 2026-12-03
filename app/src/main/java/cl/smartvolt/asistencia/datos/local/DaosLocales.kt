package cl.smartvolt.asistencia.datos.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

// Acceso local a las faenas guardadas.
@Dao
interface FaenaDao {
    @Query("SELECT * FROM faenas WHERE siteId = :siteId LIMIT 1")
    suspend fun obtener(siteId: String): FaenaLocal?

    @Upsert
    suspend fun guardar(faena: FaenaLocal)

    @Query("DELETE FROM faenas WHERE siteId = :siteId")
    suspend fun eliminar(siteId: String)

    @Query("DELETE FROM faenas")
    suspend fun limpiarTodo()
}

// Acceso local a las asistencias. Los filtros opcionales replican la API.
@Dao
interface AsistenciaDao {
    @Query(
        "SELECT * FROM asistencias " +
            "WHERE (:siteId IS NULL OR siteId = :siteId) " +
            "AND (:workerId IS NULL OR workerId = :workerId) " +
            "ORDER BY timestampMillis DESC"
    )
    suspend fun listar(siteId: String?, workerId: String?): List<AsistenciaLocal>

    @Upsert
    suspend fun guardar(asistencia: AsistenciaLocal)

    @Query("DELETE FROM asistencias")
    suspend fun limpiarTodo()
}

// Acceso local a las solicitudes de horas extra.
@Dao
interface SolicitudDao {
    @Query(
        "SELECT * FROM solicitudes " +
            "WHERE (:siteId IS NULL OR siteId = :siteId) " +
            "AND (:workerId IS NULL OR workerId = :workerId) " +
            "ORDER BY createdAtMillis DESC"
    )
    suspend fun listar(siteId: String?, workerId: String?): List<SolicitudLocal>

    @Upsert
    suspend fun guardar(solicitud: SolicitudLocal)

    @Query("DELETE FROM solicitudes")
    suspend fun limpiarTodo()
}

// Acceso local a los usuarios de la faena.
@Dao
interface UsuarioDao {
    @Query("SELECT * FROM usuarios ORDER BY nombre")
    suspend fun listar(): List<UsuarioLocal>

    @Upsert
    suspend fun guardar(usuario: UsuarioLocal)

    @Query("UPDATE usuarios SET activo = 0 WHERE id = :id")
    suspend fun marcarInactivo(id: String)

    @Query("DELETE FROM usuarios")
    suspend fun limpiarTodo()
}
