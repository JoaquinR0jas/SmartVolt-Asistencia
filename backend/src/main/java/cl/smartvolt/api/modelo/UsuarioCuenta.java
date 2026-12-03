package cl.smartvolt.api.modelo;

/**
 * Fila completa de la tabla usuarios, incluido el hash de la clave.
 * Solo se usa dentro del backend; para las respuestas se convierte con aUsuario().
 */
public record UsuarioCuenta(
        String id,
        String nombre,
        String correo,
        String claveHash,
        Rol rol,
        String faenaId,
        String capatazId,
        boolean activo,
        long creadoMillis
) {

    public Usuario aUsuario() {
        return new Usuario(id, nombre, correo, rol, faenaId, capatazId, activo);
    }
}
