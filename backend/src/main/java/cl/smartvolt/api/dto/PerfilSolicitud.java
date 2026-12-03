package cl.smartvolt.api.dto;

/**
 * Cuerpo de PUT /api/auth/perfil. La clave es opcional: si viene vacia o nula
 * se conserva la actual.
 */
public record PerfilSolicitud(
        String nombre,
        String correo,
        String clave
) {
}
