package cl.smartvolt.asistencia.datos.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

// Acceso local a las faenas guardadas.
@Dao
interface FaenaDao {
    @Query("SELECT * FROM faenas WHERE siteId = :siteId LIMIT 1")
    suspend fun obtener(siteId: String): FaenaLocal?

    @Query("SELECT * FROM faenas WHERE active = 1 LIMIT 1")
    suspend fun obtenerActiva(): FaenaLocal?

    @Upsert
    suspend fun guardar(faena: FaenaLocal)

    @Query("DELETE FROM faenas WHERE siteId = :siteId")
    suspend fun eliminar(siteId: String)

    @Query("DELETE FROM faenas")
    suspend fun limpiarTodo()

    @Query("SELECT COUNT(*) FROM faenas")
    suspend fun contar(): Int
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

    // Lote de marcas todavía no confirmadas por el backend.
    @Query(
        "SELECT * FROM asistencias WHERE syncState = 'PENDIENTE' " +
            "ORDER BY timestampMillis ASC LIMIT :limite"
    )
    suspend fun listarPendientes(limite: Int): List<AsistenciaLocal>

    @Upsert
    suspend fun guardar(asistencia: AsistenciaLocal)

    @Query("UPDATE asistencias SET syncState = 'SINCRONIZADA' WHERE id = :id")
    suspend fun marcarSincronizada(id: String)

    @Query("UPDATE asistencias SET syncState = 'SINCRONIZADA' WHERE id IN (:ids)")
    suspend fun marcarSincronizadas(ids: List<String>)

    @Query("SELECT COUNT(*) FROM asistencias")
    suspend fun contar(): Int

    @Query("SELECT COUNT(*) FROM asistencias WHERE syncState = 'PENDIENTE'")
    suspend fun contarPendientes(): Int

    @Query("DELETE FROM asistencias")
    suspend fun limpiarTodo()
}

// Acceso local a los intentos fallidos de asistencia. Se envían en lotes
// igual que las marcas y conservan el motivo del bloqueo.
@Dao
interface IntentoAsistenciaDao {
    @Query(
        "SELECT * FROM intentos_asistencia " +
            "WHERE (:siteId IS NULL OR siteId = :siteId) " +
            "AND (:workerId IS NULL OR workerId = :workerId) " +
            "ORDER BY timestampMillis DESC"
    )
    suspend fun listar(siteId: String?, workerId: String?): List<IntentoAsistenciaLocal>

    // Lote de intentos todavía no confirmados por el backend.
    @Query(
        "SELECT * FROM intentos_asistencia WHERE syncState = 'PENDIENTE' " +
            "ORDER BY timestampMillis ASC LIMIT :limite"
    )
    suspend fun listarPendientes(limite: Int): List<IntentoAsistenciaLocal>

    @Upsert
    suspend fun guardar(intento: IntentoAsistenciaLocal)

    @Query("UPDATE intentos_asistencia SET syncState = 'SINCRONIZADA' WHERE id IN (:ids)")
    suspend fun marcarSincronizados(ids: List<String>)

    @Query("SELECT COUNT(*) FROM intentos_asistencia")
    suspend fun contar(): Int

    @Query("SELECT COUNT(*) FROM intentos_asistencia WHERE syncState = 'PENDIENTE'")
    suspend fun contarPendientes(): Int

    @Query("DELETE FROM intentos_asistencia")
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

    @Query("SELECT * FROM solicitudes WHERE approvalId = :approvalId LIMIT 1")
    suspend fun obtener(approvalId: String): SolicitudLocal?

    @Query(
        "SELECT * FROM solicitudes WHERE syncState = 'PENDIENTE' " +
            "ORDER BY createdAtMillis ASC LIMIT :limite"
    )
    suspend fun listarPendientes(limite: Int): List<SolicitudLocal>

    @Upsert
    suspend fun guardar(solicitud: SolicitudLocal)

    @Query("UPDATE solicitudes SET syncState = 'SINCRONIZADA' WHERE approvalId IN (:ids)")
    suspend fun marcarSincronizadas(ids: List<String>)

    @Query("SELECT COUNT(*) FROM solicitudes")
    suspend fun contar(): Int

    @Query("SELECT COUNT(*) FROM solicitudes WHERE syncState = 'PENDIENTE'")
    suspend fun contarPendientes(): Int

    @Query("DELETE FROM solicitudes")
    suspend fun limpiarTodo()
}

// Acceso local a los usuarios de la faena.
@Dao
interface UsuarioDao {
    @Query("SELECT * FROM usuarios ORDER BY nombre")
    suspend fun listar(): List<UsuarioLocal>

    @Query("SELECT * FROM usuarios WHERE id = :id LIMIT 1")
    suspend fun buscarPorId(id: String): UsuarioLocal?

    @Query("SELECT * FROM usuarios WHERE correo = :correo COLLATE NOCASE LIMIT 1")
    suspend fun buscarPorCorreo(correo: String): UsuarioLocal?

    @Query("SELECT COUNT(*) FROM usuarios")
    suspend fun contar(): Int

    @Upsert
    suspend fun guardar(usuario: UsuarioLocal)

    @Query("UPDATE usuarios SET activo = 0 WHERE id = :id")
    suspend fun marcarInactivo(id: String)

    @Query("UPDATE usuarios SET claveHash = :claveHash WHERE id = :id")
    suspend fun actualizarClave(id: String, claveHash: String)

    @Query("DELETE FROM usuarios")
    suspend fun limpiarTodo()
}
