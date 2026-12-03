package cl.smartvolt.api.error;

/**
 * Peticion sin credenciales validas. Se responde 401.
 */
public class NoAutorizado extends RuntimeException {
    public NoAutorizado(String mensaje) {
        super(mensaje);
    }
}
