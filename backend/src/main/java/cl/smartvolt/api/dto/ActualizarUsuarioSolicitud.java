package cl.smartvolt.api.dto;

/**
 * Cuerpo de PUT /api/usuarios/{id}. Los campos nulos conservan el valor actual;
 * la clave es opcional.
 */
public record ActualizarUsuarioSolicitud(
        String nombre,
        String correo,
        String rol,
        String capatazId,
        Boolean activo,
        String clave
) {
}
