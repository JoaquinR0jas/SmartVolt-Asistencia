package cl.smartvolt.asistencia.datos.local

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario

// Conversiones entre los modelos de la app y las tablas locales de Room.
fun Faena.aLocal(): FaenaLocal = FaenaLocal(
    siteId = siteId,
    name = name,
    address = address,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    perimeterVersion = perimeterVersion,
    active = active
)

fun FaenaLocal.aDominio(): Faena = Faena(
    siteId = siteId,
    name = name,
    address = address,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    perimeterVersion = perimeterVersion,
    active = active
)

fun Asistencia.aLocal(): AsistenciaLocal = AsistenciaLocal(
    id = id,
    workerId = workerId,
    siteId = siteId,
    timestampMillis = timestampMillis,
    type = type,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    beaconId = beaconId,
    rssi = rssi,
    mockSignal = mockSignal,
    syncState = syncState
)

fun AsistenciaLocal.aDominio(): Asistencia = Asistencia(
    id = id,
    workerId = workerId,
    siteId = siteId,
    timestampMillis = timestampMillis,
    type = type,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    beaconId = beaconId,
    rssi = rssi,
    mockSignal = mockSignal,
    syncState = syncState
)

fun SolicitudHoraExtra.aLocal(): SolicitudLocal = SolicitudLocal(
    approvalId = approvalId,
    workerId = workerId,
    siteId = siteId,
    dateMillis = dateMillis,
    authorizedStartMillis = authorizedStartMillis,
    authorizedEndMillis = authorizedEndMillis,
    approverRole = approverRole,
    approverId = approverId,
    status = status,
    reason = reason,
    decisionNote = decisionNote,
    createdAtMillis = createdAtMillis
)

fun SolicitudLocal.aDominio(): SolicitudHoraExtra = SolicitudHoraExtra(
    approvalId = approvalId,
    workerId = workerId,
    siteId = siteId,
    dateMillis = dateMillis,
    authorizedStartMillis = authorizedStartMillis,
    authorizedEndMillis = authorizedEndMillis,
    approverRole = approverRole,
    approverId = approverId,
    status = status,
    reason = reason,
    decisionNote = decisionNote,
    createdAtMillis = createdAtMillis
)

fun Usuario.aLocal(): UsuarioLocal = UsuarioLocal(
    id = id,
    nombre = nombre,
    correo = correo,
    rol = rol.name,
    faenaId = faenaId,
    capatazId = capatazId,
    activo = activo
)

fun UsuarioLocal.aDominio(): Usuario = Usuario(
    id = id,
    nombre = nombre,
    correo = correo,
    rol = runCatching { Rol.valueOf(rol) }.getOrDefault(Rol.OBRERO),
    faenaId = faenaId,
    capatazId = capatazId,
    activo = activo
)
