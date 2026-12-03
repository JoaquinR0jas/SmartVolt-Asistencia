package cl.smartvolt.asistencia.modelo

// Roles tal como los usa el backend, tanto en el JSON como en la tabla usuarios.
enum class Rol(val etiqueta: String) {
    ADMIN("Administrador"),
    CAPATAZ("Capataz"),
    OBRERO("Obrero")
}

// Usuario autenticado o miembro de una cuadrilla.
// Los nombres de los campos coinciden exactamente con el JSON del backend:
// id, nombre, correo, rol, faenaId, capatazId y activo.
data class Usuario(
    val id: String,
    val nombre: String,
    val correo: String,
    val rol: Rol,
    val faenaId: String,
    val capatazId: String? = null,
    val activo: Boolean = true
)
