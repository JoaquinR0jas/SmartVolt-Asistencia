package cl.smartvolt.api.error;

/**
 * El recurso ya existe (por ejemplo un id repetido). Se responde 409.
 */
public class Conflicto extends RuntimeException {
    public Conflicto(String mensaje) {
        super(mensaje);
    }
}
