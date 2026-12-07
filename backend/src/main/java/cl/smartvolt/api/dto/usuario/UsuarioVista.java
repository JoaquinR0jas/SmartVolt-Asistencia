package cl.smartvolt.api.dto.usuario;

import cl.smartvolt.api.dto.comun.FechasApi;

import cl.smartvolt.api.modelo.usuario.Usuario;

/**
 * Perfil saneado enriquecido para GET /api/usuarios.
 * Agrega la fecha de creacion legible y mantiene los millis originales.
 * No contiene claves, hashes ni PIN.
 */
public record UsuarioVista(
        String id,
        String nombre,
        String correo,
        String rol,
        String faenaId,
        String capatazId,
        boolean activo,
        long creadoMillis,
        String fechaCreacion
) {

    public static UsuarioVista desde(Usuario usuario) {
        return new UsuarioVista(
                usuario.id(),
                usuario.nombre(),
                usuario.correo(),
                usuario.rol(),
                usuario.faenaId(),
                usuario.capatazId(),
                usuario.activo(),
                usuario.creadoMillis(),
                FechasApi.legible(usuario.creadoMillis())
        );
    }
}
