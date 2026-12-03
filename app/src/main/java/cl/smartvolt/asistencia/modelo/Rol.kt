package cl.smartvolt.asistencia.modelo

// Roles tal como los usa el backend, tanto en el JSON como en la tabla usuarios.
// SUPERVISOR es el cuarto rol: puede revisar la faena y los usuarios, pero no
// editarlos. El administrador es el único que crea cuentas y cambia la faena.
enum class Rol(val etiqueta: String) {
    ADMIN("Administrador"),
    SUPERVISOR("Supervisor"),
    CAPATAZ("Capataz"),
    OBRERO("Obrero")
}
