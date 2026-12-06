package cl.smartvolt.asistencia.modelo

// data class simple: la faena se guarda en el microservicio REST
data class Faena(
    val siteId: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val perimeterVersion: Int = 1,
    val active: Boolean = true
)

// si no hay faena guardada usamos esta de ejemplo
fun faenaPorDefecto(): Faena = Faena(
    siteId = Asistencia.SITE_ID,
    name = "Faena Andes",
    address = "Camino a Farellones km 12, Lo Barnechea",
    latitude = -33.3500,
    longitude = -70.5200,
    radiusMeters = 300
)

// Faena que siembra la app la primera vez; el administrador puede editarla.
fun faenaSemilla(): Faena = faenaPorDefecto()
