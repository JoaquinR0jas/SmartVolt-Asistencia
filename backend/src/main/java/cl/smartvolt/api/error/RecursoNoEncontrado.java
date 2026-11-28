package cl.smartvolt.api.error;

/**
 * Recurso inexistente. Se responde 404.
 */
public class RecursoNoEncontrado extends RuntimeException {
    public RecursoNoEncontrado(String mensaje) {
        super(mensaje);
    }
}
