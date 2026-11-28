package cl.smartvolt.api.error;

/**
 * Datos invalidos en el cuerpo o en los parametros de una peticion. Se responde 400.
 */
public class DatosInvalidos extends RuntimeException {
    public DatosInvalidos(String mensaje) {
        super(mensaje);
    }
}
