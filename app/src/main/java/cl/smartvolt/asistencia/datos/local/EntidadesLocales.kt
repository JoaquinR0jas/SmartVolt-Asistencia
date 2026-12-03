package cl.smartvolt.asistencia.datos.local

import androidx.room.Entity
import androidx.room.PrimaryKey

// Copia local de la faena para poder mostrarla sin conexión.
@Entity(tableName = "faenas")
data class FaenaLocal(
    @PrimaryKey val siteId: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val perimeterVersion: Int,
    val active: Boolean
)

// Copia local de una marca de asistencia.
@Entity(tableName = "asistencias")
data class AsistenciaLocal(
    @PrimaryKey val id: String,
    val workerId: String,
    val siteId: String,
    val timestampMillis: Long,
    val type: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val beaconId: String?,
    val rssi: Int?,
    val mockSignal: Boolean,
    val syncState: String
)

// Copia local de una solicitud de horas extra.
@Entity(tableName = "solicitudes")
data class SolicitudLocal(
    @PrimaryKey val approvalId: String,
    val workerId: String,
    val siteId: String,
    val dateMillis: Long,
    val authorizedStartMillis: Long,
    val authorizedEndMillis: Long,
    val approverRole: String,
    val approverId: String,
    val status: String,
    val reason: String?,
    val decisionNote: String?,
    val createdAtMillis: Long
)

// Copia local de un usuario de la faena.
@Entity(tableName = "usuarios")
data class UsuarioLocal(
    @PrimaryKey val id: String,
    val nombre: String,
    val correo: String,
    val rol: String,
    val faenaId: String,
    val capatazId: String?,
    val activo: Boolean
)
