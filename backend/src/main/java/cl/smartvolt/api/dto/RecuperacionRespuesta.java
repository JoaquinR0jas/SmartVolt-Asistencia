package cl.smartvolt.api.dto;

/**
 * Respuesta de POST /api/auth/recuperar. Si el correo no existe, el mensaje es
 * generico y claveTemporal viene vacia para no revelar si la cuenta existe.
 */
public record RecuperacionRespuesta(String mensaje, String claveTemporal) {
}
