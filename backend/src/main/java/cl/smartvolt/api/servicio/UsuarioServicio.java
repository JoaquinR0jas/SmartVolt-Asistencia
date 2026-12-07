package cl.smartvolt.api.servicio;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.repositorio.UsuarioRepositorio;

/**
 * Lista y sincroniza los perfiles saneados que envia la app.
 *
 * El backend no autentica: no recibe claves ni las devuelve. Solo guarda los
 * campos visibles del perfil y el nombre para resolver las marcas.
 */
@Service
public class UsuarioServicio {

    private static final Set<String> ROLES_VALIDOS =
            Set.of("ADMIN", "SUPERVISOR", "CAPATAZ", "OBRERO");

    private final UsuarioRepositorio usuarios;

    public UsuarioServicio(UsuarioRepositorio usuarios) {
        this.usuarios = usuarios;
    }

    /** Devuelve la lista completa y ordenada de perfiles saneados. */
    public List<Usuario> listar() {
        return usuarios.listar();
    }

    /**
     * Recibe un lote de perfiles saneados y hace upsert por id. Responde
     * cuantos perfiles llegaron, igual que los lotes de marcas y solicitudes.
     */
    public Map<String, Integer> sincronizar(List<Usuario> lote) {
        if (lote == null) {
            throw new DatosInvalidos("El lote de usuarios es obligatorio");
        }
        for (Usuario usuario : lote) {
            validar(usuario);
        }
        for (Usuario usuario : lote) {
            usuarios.guardar(sanear(usuario));
        }
        return Map.of("recibidas", lote.size());
    }

    private void validar(Usuario usuario) {
        if (usuario == null) {
            throw new DatosInvalidos("El usuario no puede ser nulo");
        }
        if (usuario.id() == null || usuario.id().isBlank()) {
            throw new DatosInvalidos("El id del usuario es obligatorio");
        }
        if (usuario.nombre() == null || usuario.nombre().isBlank()) {
            throw new DatosInvalidos("El nombre del usuario es obligatorio");
        }
        if (usuario.correo() == null || usuario.correo().isBlank()) {
            throw new DatosInvalidos("El correo del usuario es obligatorio");
        }
        if (usuario.rol() == null || !ROLES_VALIDOS.contains(usuario.rol().trim().toUpperCase())) {
            throw new DatosInvalidos("El rol del usuario no es valido");
        }
        if (usuario.faenaId() == null || usuario.faenaId().isBlank()) {
            throw new DatosInvalidos("La faena del usuario es obligatoria");
        }
    }

    /**
     * Normaliza textos y completa creadoMillis cuando el cliente no lo envia.
     * No hay ningun campo de clave que sanear porque el record no lo tiene.
     */
    private Usuario sanear(Usuario usuario) {
        String capataz = usuario.capatazId();
        return new Usuario(
                usuario.id().trim(),
                usuario.nombre().trim(),
                usuario.correo().trim(),
                usuario.rol().trim().toUpperCase(),
                usuario.faenaId().trim(),
                capataz == null || capataz.isBlank() ? null : capataz.trim(),
                usuario.activo(),
                usuario.creadoMillis() > 0 ? usuario.creadoMillis() : System.currentTimeMillis()
        );
    }
}
