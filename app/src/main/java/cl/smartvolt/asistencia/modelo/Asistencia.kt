package cl.smartvolt.asistencia.modelo

// una marca es una entrada o una salida, no las dos juntas
// data class simple: la persistencia ahora vive en el microservicio REST
data class Asistencia(
    val id: String,
    val workerId: String,
    val siteId: String,
    val timestampMillis: Long,
    val type: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val beaconId: String? = null,
    val rssi: Int? = null,
    val mockSignal: Boolean = false,
    val syncState: String = PENDING_SYNC
) {
    val esEntrada: Boolean
        get() = type == TYPE_CHECK_IN

    companion object {
        const val TYPE_CHECK_IN = "CHECK_IN"
        const val TYPE_CHECK_OUT = "CHECK_OUT"
        // Room es la fuente principal: toda marca nace pendiente de sincronizar.
        const val PENDING_SYNC = "PENDIENTE"
        const val SYNCED = "SINCRONIZADA"
        const val WORKER_ID = "OBR-001"
        const val SITE_ID = "FAENA-DEMO-01"
    }
}
