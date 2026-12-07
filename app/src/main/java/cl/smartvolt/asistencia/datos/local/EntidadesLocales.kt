package cl.smartvolt.asistencia.datos.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Faena local: Room es la fuente principal y el backend opcional la recibe por PUT.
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

// Marca de asistencia guardada primero en el teléfono. syncState vale
// PENDIENTE hasta que WorkManager confirma el envío al backend.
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

// Intento fallido de marca: queda en el teléfono con el motivo del bloqueo
// (geocerca, GPS, baliza, permisos, duplicado o error de guardado) y nace
// PENDIENTE hasta que WorkManager confirma el envío al backend.
@Entity(tableName = "intentos_asistencia")
data class IntentoAsistenciaLocal(
    @PrimaryKey val id: String,
    val workerId: String,
    val siteId: String,
    val timestampMillis: Long,
    val type: String,
    val reason: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val beaconId: String?,
    val syncState: String
)

// Solicitud de horas extra creada y decidida localmente.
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
    val createdAtMillis: Long,
    val syncState: String
)

// Usuario local con la clave guardada como hash PBKDF2, nunca en texto plano.
@Entity(
    tableName = "usuarios",
    indices = [Index(value = ["correo"], unique = true)]
)
data class UsuarioLocal(
    @PrimaryKey val id: String,
    val nombre: String,
    val correo: String,
    val claveHash: String,
    val rol: String,
    val faenaId: String,
    val capatazId: String?,
    val activo: Boolean,
    val creadoMillis: Long
)
