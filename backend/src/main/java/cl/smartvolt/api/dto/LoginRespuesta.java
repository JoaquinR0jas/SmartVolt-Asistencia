package cl.smartvolt.api.dto;

import cl.smartvolt.api.modelo.Usuario;

/**
 * Respuesta de POST /api/auth/login.
 */
public record LoginRespuesta(String token, Usuario usuario) {
}
