package cl.smartvolt.api.dto;

/**
 * Cuerpo de POST /api/auth/login.
 */
public record LoginSolicitud(String correo, String clave) {
}
