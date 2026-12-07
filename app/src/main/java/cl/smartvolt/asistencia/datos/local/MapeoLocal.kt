package cl.smartvolt.asistencia.datos.local

import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.IntentoAsistencia
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.modelo.UsuarioSaneado

// Conversiones entre los modelos de la app y las tablas locales de Room.
// Hay que pasar todos los campos: si falta uno, el dato local queda incompleto.

// De dominio a tabla local (lo que se guarda en Room).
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

// La asistencia guarda coordenadas y datos de la baliza; se copian tal cual
// para que el reporte local no pierda esa evidencia.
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

fun IntentoAsistencia.aLocal(): IntentoAsistenciaLocal = IntentoAsistenciaLocal(
    id = id,
    workerId = workerId,
    siteId = siteId,
    timestampMillis = timestampMillis,
    type = type,
    reason = reason,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    beaconId = beaconId,
    syncState = syncState
)

fun IntentoAsistenciaLocal.aDominio(): IntentoAsistencia = IntentoAsistencia(
    id = id,
    workerId = workerId,
    siteId = siteId,
    timestampMillis = timestampMillis,
    type = type,
    reason = reason,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    beaconId = beaconId,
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
    createdAtMillis = createdAtMillis,
    syncState = syncState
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
    createdAtMillis = createdAtMillis,
    syncState = syncState
)

// El hash de la clave se pasa aparte: el modelo de dominio no lo expone a la UI.
fun Usuario.aLocal(
    claveHash: String = "",
    creadoMillis: Long = System.currentTimeMillis()
): UsuarioLocal = UsuarioLocal(
    id = id,
    nombre = nombre,
    correo = correo,
    claveHash = claveHash,
    rol = rol.name,
    faenaId = faenaId,
    capatazId = capatazId,
    activo = activo,
    creadoMillis = creadoMillis
)

// De tabla local a dominio (lo que se muestra en pantalla). Si el rol guardado
// no existe, se usa OBRERO para no caer en una excepción.
fun UsuarioLocal.aDominio(): Usuario = Usuario(
    id = id,
    nombre = nombre,
    correo = correo,
    rol = runCatching { Rol.valueOf(rol) }.getOrDefault(Rol.OBRERO),
    faenaId = faenaId,
    capatazId = capatazId,
    activo = activo
)

// Perfil seguro para el backend. Deja fuera claveHash y cualquier dato de
// autenticacion: la clave nunca sale del telefono.
fun UsuarioLocal.aSaneado(): UsuarioSaneado = UsuarioSaneado(
    id = id,
    nombre = nombre,
    correo = correo,
    rol = rol,
    faenaId = faenaId,
    capatazId = capatazId,
    activo = activo,
    creadoMillis = creadoMillis
)
