package cl.smartvolt.asistencia.modelo

// Perfil saneado que la app comparte con el backend opcional.
// No incluye clave, claveHash ni PIN: esos datos se quedan en Room.
// Los nombres coinciden con el JSON de POST /api/sync/usuarios y GET /api/usuarios.
data class UsuarioSaneado(
    val id: String,
    val nombre: String,
    val correo: String,
    val rol: String,
    val faenaId: String,
    val capatazId: String?,
    val activo: Boolean,
    val creadoMillis: Long
)
