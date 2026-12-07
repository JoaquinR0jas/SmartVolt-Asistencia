package cl.smartvolt.api.servicio.usuario;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.modelo.usuario.Usuario;
import cl.smartvolt.api.repositorio.usuario.UsuarioRepositorio;

/**
 * Lista y sincroniza los perfiles saneados que envia la app.
 *
 * El backend no autentica: no recibe claves ni las devuelve. Solo guarda los
 * campos visibles del perfil y el nombre para resolver las marcas.
 */
@Service
public class UsuarioServicio {

    private static final Set<String> ROLES_VALIDOS =
            Set.of("ADMIN", "CAPATAZ", "OBRERO");
    private static final Pattern CORREO_VALIDO =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int LIMITE_POR_DEFECTO = 500;
    private static final int LIMITE_MAXIMO = 1000;

    private final UsuarioRepositorio usuarios;

    public UsuarioServicio(UsuarioRepositorio usuarios) {
        this.usuarios = usuarios;
    }

    /** Devuelve la lista completa y ordenada de perfiles saneados. */
    public List<Usuario> listar() {
        return listar(null);
    }

    /** Devuelve un maximo de perfiles para no exponer una lista sin limite. */
    public List<Usuario> listar(Integer limite) {
        return usuarios.listar(limite(limite));
    }

    /**
     * Recibe un lote de perfiles saneados y hace upsert por id. Responde
     * cuantos perfiles llegaron, igual que los lotes de marcas y solicitudes.
     */
    @Transactional
    public Map<String, Integer> sincronizar(List<Usuario> lote) {
        if (lote == null) {
            throw new DatosInvalidos("El lote de usuarios es obligatorio");
        }
        if (lote.isEmpty()) {
            throw new DatosInvalidos("El lote de usuarios no puede estar vacio");
        }

        List<Usuario> saneados = new ArrayList<>(lote.size());
        Set<String> ids = new HashSet<>();
        for (Usuario usuario : lote) {
            validar(usuario);
            Usuario saneado = sanear(usuario);
            if (!ids.add(saneado.id())) {
                throw new DatosInvalidos(
                        "El id del usuario esta repetido en el lote: " + saneado.id());
            }
            saneados.add(saneado);
        }
        for (Usuario usuario : saneados) {
            usuarios.guardar(usuario);
        }
        return Map.of("recibidas", saneados.size());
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
        if (!CORREO_VALIDO.matcher(usuario.correo().trim()).matches()) {
            throw new DatosInvalidos("El correo del usuario no es valido");
        }
        if (usuario.rol() == null || !ROLES_VALIDOS.contains(usuario.rol().trim().toUpperCase(Locale.ROOT))) {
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
                usuario.rol().trim().toUpperCase(Locale.ROOT),
                usuario.faenaId().trim(),
                capataz == null || capataz.isBlank() ? null : capataz.trim(),
                usuario.activo(),
                usuario.creadoMillis() > 0 ? usuario.creadoMillis() : System.currentTimeMillis()
        );
    }

    private int limite(Integer limite) {
        if (limite == null) {
            return LIMITE_POR_DEFECTO;
        }
        if (limite < 1 || limite > LIMITE_MAXIMO) {
            throw new DatosInvalidos(
                    "El limite debe estar entre 1 y " + LIMITE_MAXIMO);
        }
        return limite;
    }
}
