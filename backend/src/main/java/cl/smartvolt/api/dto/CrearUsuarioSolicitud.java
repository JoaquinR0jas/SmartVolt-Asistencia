package cl.smartvolt.api.dto;

/**
 * Cuerpo de POST /api/usuarios. Permite crear OBRERO, CAPATAZ o SUPERVISOR.
 */
public record CrearUsuarioSolicitud(
        String nombre,
        String correo,
        String clave,
        String rol,
        String capatazId
) {
}
