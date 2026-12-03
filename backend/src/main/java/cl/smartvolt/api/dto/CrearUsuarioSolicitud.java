package cl.smartvolt.api.dto;

/**
 * Cuerpo de POST /api/usuarios. Solo permite crear OBRERO o CAPATAZ.
 */
public record CrearUsuarioSolicitud(
        String nombre,
        String correo,
        String clave,
        String rol,
        String capatazId
) {
}
