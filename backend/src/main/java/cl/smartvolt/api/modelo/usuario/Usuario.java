package cl.smartvolt.api.modelo.usuario;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Usuario saneado que la app comparte con el backend solo para que la lista
 * pueda verse en el navegador y para resolver el nombre del trabajador en las
 * marcas y solicitudes.
 *
 * No existe clave, PIN ni hash: ese dato nunca sale del telefono. Si un cliente
 * intenta enviar campos extra (por ejemplo claveHash), Jackson los ignora.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Usuario(
        String id,
        String nombre,
        String correo,
        String rol,
        String faenaId,
        String capatazId,
        boolean activo,
        long creadoMillis
) {
}
