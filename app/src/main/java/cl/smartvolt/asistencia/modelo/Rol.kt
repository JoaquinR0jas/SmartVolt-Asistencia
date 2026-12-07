package cl.smartvolt.asistencia.modelo

// Roles que usa la app. El capataz revisa el panel y el registro de su faena,
// el administrador crea cuentas y cambia la faena, y el obrero solo marca.
enum class Rol(val etiqueta: String) {
    ADMIN("Administrador"),
    CAPATAZ("Capataz"),
    OBRERO("Obrero")
}
