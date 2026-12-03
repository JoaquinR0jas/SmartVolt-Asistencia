package cl.smartvolt.api.dto;

/**
 * Cuerpo de POST /api/auth/registro. El rol siempre es OBRERO y la faena la
 * asigna el backend.
 */
public record RegistroSolicitud(
        String nombre,
        String correo,
        String clave
) {
}
