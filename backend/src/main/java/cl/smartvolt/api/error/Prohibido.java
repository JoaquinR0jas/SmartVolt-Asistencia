package cl.smartvolt.api.error;

/**
 * El usuario esta autenticado pero su rol no permite la accion. Se responde 403.
 */
public class Prohibido extends RuntimeException {
    public Prohibido(String mensaje) {
        super(mensaje);
    }
}
