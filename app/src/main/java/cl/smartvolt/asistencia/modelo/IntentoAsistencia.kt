package cl.smartvolt.asistencia.modelo

// Intento de asistencia que no se pudo concretar. Se guarda primero en Room,
// igual que una marca, para que quede el registro visible y se sincronice
// despues. El motivo explica el bloqueo: geocerca, GPS, baliza, permisos,
// duplicado o error al guardar.
data class IntentoAsistencia(
    val id: String,
    val workerId: String,
    val siteId: String,
    val timestampMillis: Long,
    val type: String,
    val reason: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val beaconId: String? = null,
    val syncState: String = PENDING_SYNC
) {
    companion object {
        // Room es la fuente principal: todo intento nace pendiente de envío.
        const val PENDING_SYNC = "PENDIENTE"
        const val SYNCED = "SINCRONIZADA"
    }
}
