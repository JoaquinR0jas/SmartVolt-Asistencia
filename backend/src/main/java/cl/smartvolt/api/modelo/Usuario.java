package cl.smartvolt.api.modelo;

/**
 * Usuario tal como lo consume la app Android. Nunca incluye la clave ni el hash.
 */
public record Usuario(
        String id,
        String nombre,
        String correo,
        Rol rol,
        String faenaId,
        String capatazId,
        boolean activo
) {
}
