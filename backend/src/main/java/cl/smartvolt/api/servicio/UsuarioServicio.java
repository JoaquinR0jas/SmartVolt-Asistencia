package cl.smartvolt.api.servicio;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import cl.smartvolt.api.dto.ActualizarUsuarioSolicitud;
import cl.smartvolt.api.dto.CrearUsuarioSolicitud;
import cl.smartvolt.api.dto.LoginRespuesta;
import cl.smartvolt.api.dto.PerfilSolicitud;
import cl.smartvolt.api.dto.RecuperacionRespuesta;
import cl.smartvolt.api.dto.RecuperacionSolicitud;
import cl.smartvolt.api.dto.RegistroSolicitud;
import cl.smartvolt.api.error.Conflicto;
import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.error.NoAutorizado;
import cl.smartvolt.api.error.Prohibido;
import cl.smartvolt.api.error.RecursoNoEncontrado;
import cl.smartvolt.api.modelo.Rol;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.modelo.UsuarioCuenta;
import cl.smartvolt.api.repositorio.UsuarioRepositorio;

/**
 * Reglas de negocio de usuarios, roles y cuadrillas.
 */
@Service
public class UsuarioServicio {

    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final String MENSAJE_RECUPERACION =
            "Si el correo esta registrado, se genero una clave temporal.";
    private static final String MENSAJE_ULTIMO_ADMIN =
            "No se puede desactivar ni cambiar el rol del ultimo administrador activo";
    private static final char[] ALFABETO_TEMPORAL =
            "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int LARGO_CLAVE_TEMPORAL = 10;

    private final UsuarioRepositorio repositorio;
    private final PasswordEncoder encoder;
    private final AutenticacionServicio autenticacion;
    private final String faenaPorDefecto;
    private final SecureRandom aleatorio = new SecureRandom();

    public UsuarioServicio(
            UsuarioRepositorio repositorio,
            PasswordEncoder encoder,
            AutenticacionServicio autenticacion,
            @Value("${smartvolt.faena-default:FAENA-DEMO-01}") String faenaPorDefecto) {
        this.repositorio = repositorio;
        this.encoder = encoder;
        this.autenticacion = autenticacion;
        this.faenaPorDefecto = faenaPorDefecto;
    }

    /**
     * Registro publico: siempre crea un OBRERO activo sin capataz asignado y
     * devuelve un token listo para usar. El capataz se asigna despues desde la
     * administracion.
     */
    public LoginRespuesta registrar(RegistroSolicitud solicitud) {
        if (solicitud == null) {
            throw new DatosInvalidos("El cuerpo del registro es obligatorio");
        }

        String nombre = validarNombre(solicitud.nombre());
        String correo = validarCorreo(solicitud.correo(), null);
        String clave = validarClaveObligatoria(solicitud.clave());

        UsuarioCuenta cuenta = new UsuarioCuenta(
                nuevoId(),
                nombre,
                correo,
                encoder.encode(clave),
                Rol.OBRERO,
                faenaPorDefecto,
                null,
                true,
                System.currentTimeMillis()
        );
        repositorio.insertar(cuenta);
        return autenticacion.abrirSesion(cuenta);
    }

    /**
     * Recuperacion de clave. Genera una clave temporal y la guarda con BCrypt.
     * Si el correo no existe o la cuenta esta inactiva, responde el mismo
     * mensaje y una clave temporal vacia para no revelar cuentas.
     */
    public RecuperacionRespuesta recuperar(RecuperacionSolicitud solicitud) {
        String correo = AutenticacionServicio.normalizarCorreo(
                solicitud == null ? null : solicitud.correo());

        if (correo == null || correo.isBlank()) {
            return new RecuperacionRespuesta(MENSAJE_RECUPERACION, "");
        }

        Optional<UsuarioCuenta> encontrada = repositorio.buscarPorCorreo(correo)
                .filter(UsuarioCuenta::activo);
        if (encontrada.isEmpty()) {
            return new RecuperacionRespuesta(MENSAJE_RECUPERACION, "");
        }

        UsuarioCuenta actual = encontrada.get();
        if (actual.rol() == Rol.ADMIN) {
            // El administrador de demo no expone ni cambia su clave.
            return new RecuperacionRespuesta(MENSAJE_RECUPERACION, "");
        }

        String claveTemporal = generarClaveTemporal();
        UsuarioCuenta actualizada = new UsuarioCuenta(
                actual.id(),
                actual.nombre(),
                actual.correo(),
                encoder.encode(claveTemporal),
                actual.rol(),
                actual.faenaId(),
                actual.capatazId(),
                actual.activo(),
                actual.creadoMillis()
        );
        repositorio.actualizar(actualizada);
        return new RecuperacionRespuesta(MENSAJE_RECUPERACION, claveTemporal);
    }

    /**
     * Modificacion del propio perfil. Solo cambia nombre, correo y,
     * opcionalmente, la clave. Conserva rol, faena, capataz y estado.
     */
    public Usuario actualizarPerfil(Usuario actor, PerfilSolicitud solicitud) {
        if (actor == null) {
            throw new NoAutorizado("Debe iniciar sesion");
        }
        if (solicitud == null) {
            throw new DatosInvalidos("El cuerpo del perfil es obligatorio");
        }

        UsuarioCuenta actual = repositorio.buscarPorId(actor.id())
                .orElseThrow(() -> new NoAutorizado("Debe iniciar sesion"));

        String nombre = validarNombre(solicitud.nombre());
        String correo = validarCorreo(solicitud.correo(), actual.id());
        String claveHash = actual.claveHash();
        if (limpiar(solicitud.clave()) != null) {
            claveHash = encoder.encode(validarClaveObligatoria(solicitud.clave()));
        }

        UsuarioCuenta actualizada = new UsuarioCuenta(
                actual.id(),
                nombre,
                correo,
                claveHash,
                actual.rol(),
                actual.faenaId(),
                actual.capatazId(),
                actual.activo(),
                actual.creadoMillis()
        );
        repositorio.actualizar(actualizada);
        return actualizada.aUsuario();
    }

    public List<Usuario> listar(String rol, String capatazId) {
        return repositorio.listar(normalizarFiltroRol(rol), limpiar(capatazId));
    }

    public List<Usuario> cuadrilla(Usuario actor, String capatazId) {
        boolean esAdmin = actor.rol() == Rol.ADMIN;
        boolean esSupervisor = actor.rol() == Rol.SUPERVISOR;
        boolean esSuPropiaCuadrilla = actor.rol() == Rol.CAPATAZ && actor.id().equals(capatazId);
        if (!esAdmin && !esSupervisor && !esSuPropiaCuadrilla) {
            throw new Prohibido("No tiene permiso para ver esta cuadrilla");
        }
        String id = limpiar(capatazId);
        if (id == null) {
            throw new DatosInvalidos("El capataz es obligatorio");
        }
        return repositorio.listarCuadrilla(id);
    }

    public Usuario crear(Usuario actor, CrearUsuarioSolicitud solicitud) {
        if (solicitud == null) {
            throw new DatosInvalidos("El cuerpo del usuario es obligatorio");
        }

        Rol rol = parseRolNuevo(solicitud.rol());
        String nombre = validarNombre(solicitud.nombre());
        String correo = validarCorreo(solicitud.correo(), null);
        String clave = validarClaveObligatoria(solicitud.clave());
        String capatazId = validarCapataz(rol, solicitud.capatazId(), null);

        String faenaId = actor != null && limpiar(actor.faenaId()) != null
                ? actor.faenaId()
                : faenaPorDefecto;

        UsuarioCuenta cuenta = new UsuarioCuenta(
                nuevoId(),
                nombre,
                correo,
                encoder.encode(clave),
                rol,
                faenaId,
                capatazId,
                true,
                System.currentTimeMillis()
        );
        repositorio.insertar(cuenta);
        return cuenta.aUsuario();
    }

    public Usuario actualizar(String id, ActualizarUsuarioSolicitud solicitud) {
        if (solicitud == null) {
            throw new DatosInvalidos("El cuerpo del usuario es obligatorio");
        }

        UsuarioCuenta actual = repositorio.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontrado("El usuario no existe"));

        Rol rol;
        if (solicitud.rol() == null) {
            rol = actual.rol();
        } else {
            rol = parseRol(solicitud.rol());
            if (rol == Rol.ADMIN && actual.rol() != Rol.ADMIN) {
                throw new DatosInvalidos("El rol debe ser OBRERO, CAPATAZ o SUPERVISOR");
            }
        }

        boolean nuevoActivo = solicitud.activo() == null ? actual.activo() : solicitud.activo();
        boolean quitaAdmin = actual.rol() == Rol.ADMIN && actual.activo()
                && (rol != Rol.ADMIN || !nuevoActivo);
        if (quitaAdmin && repositorio.contarAdminsActivos() <= 1) {
            throw new Conflicto(MENSAJE_ULTIMO_ADMIN);
        }

        String nombre = solicitud.nombre() == null
                ? actual.nombre()
                : validarNombre(solicitud.nombre());
        String correo = solicitud.correo() == null
                ? actual.correo()
                : validarCorreo(solicitud.correo(), actual.id());

        String capatazId;
        if (rol == Rol.ADMIN) {
            if (limpiar(solicitud.capatazId()) != null) {
                throw new DatosInvalidos("Un administrador no puede tener capataz");
            }
            capatazId = null;
        } else if (rol == Rol.CAPATAZ || rol == Rol.SUPERVISOR) {
            if (limpiar(solicitud.capatazId()) != null) {
                String mensaje = rol == Rol.CAPATAZ
                        ? "Un capataz no puede tener capataz"
                        : "Un supervisor no puede tener capataz";
                throw new DatosInvalidos(mensaje);
            }
            capatazId = null;
        } else {
            String candidato = solicitud.capatazId() == null
                    ? actual.capatazId()
                    : solicitud.capatazId();
            capatazId = validarCapataz(Rol.OBRERO, candidato, actual.id());
        }

        String claveHash = actual.claveHash();
        if (limpiar(solicitud.clave()) != null) {
            claveHash = encoder.encode(validarClaveObligatoria(solicitud.clave()));
        }

        UsuarioCuenta actualizado = new UsuarioCuenta(
                actual.id(),
                nombre,
                correo,
                claveHash,
                rol,
                actual.faenaId(),
                capatazId,
                nuevoActivo,
                actual.creadoMillis()
        );
        repositorio.actualizar(actualizado);
        return actualizado.aUsuario();
    }

    public Usuario darDeBaja(String id) {
        UsuarioCuenta actual = repositorio.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontrado("El usuario no existe"));
        if (!actual.activo()) {
            return actual.aUsuario();
        }
        if (actual.rol() == Rol.ADMIN && repositorio.contarAdminsActivos() <= 1) {
            throw new Conflicto(MENSAJE_ULTIMO_ADMIN);
        }

        UsuarioCuenta desactivado = new UsuarioCuenta(
                actual.id(),
                actual.nombre(),
                actual.correo(),
                actual.claveHash(),
                actual.rol(),
                actual.faenaId(),
                actual.capatazId(),
                false,
                actual.creadoMillis()
        );
        repositorio.actualizar(desactivado);
        return desactivado.aUsuario();
    }

    public void exigirAdmin(Usuario actor) {
        if (actor == null || actor.rol() != Rol.ADMIN) {
            throw new Prohibido("Solo un administrador puede realizar esta accion");
        }
    }

    /**
     * Lectura de usuarios: la permite ADMIN y tambien SUPERVISOR, que solo
     * consulta. Crear, editar y dar de baja siguen exigiendo ADMIN.
     */
    public void exigirLecturaUsuarios(Usuario actor) {
        if (actor == null || (actor.rol() != Rol.ADMIN && actor.rol() != Rol.SUPERVISOR)) {
            throw new Prohibido("Solo un administrador o supervisor puede ver los usuarios");
        }
    }

    private String validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new DatosInvalidos("El nombre es obligatorio");
        }
        String limpio = nombre.trim();
        if (limpio.length() < 3 || limpio.length() > 80) {
            throw new DatosInvalidos("El nombre debe tener entre 3 y 80 caracteres");
        }
        return limpio;
    }

    private String validarCorreo(String correo, String idActual) {
        String limpio = AutenticacionServicio.normalizarCorreo(correo);
        if (limpio == null || limpio.isBlank() || !CORREO.matcher(limpio).matches()) {
            throw new DatosInvalidos("El correo no es valido");
        }
        boolean repetido = repositorio.buscarPorCorreo(limpio)
                .filter(cuenta -> idActual == null || !cuenta.id().equals(idActual))
                .isPresent();
        if (repetido) {
            throw new Conflicto("El correo ya esta registrado");
        }
        return limpio;
    }

    private String validarClaveObligatoria(String clave) {
        if (clave == null || clave.length() < 6) {
            throw new DatosInvalidos("La clave debe tener al menos 6 caracteres");
        }
        return clave;
    }

    private String validarCapataz(Rol rol, String capatazId, String propioId) {
        if (rol == Rol.CAPATAZ) {
            if (limpiar(capatazId) != null) {
                throw new DatosInvalidos("Un capataz no puede tener capataz");
            }
            return null;
        }
        if (rol == Rol.SUPERVISOR) {
            if (limpiar(capatazId) != null) {
                throw new DatosInvalidos("Un supervisor no puede tener capataz");
            }
            return null;
        }
        if (rol != Rol.OBRERO) {
            throw new DatosInvalidos("El rol debe ser OBRERO, CAPATAZ o SUPERVISOR");
        }

        String id = limpiar(capatazId);
        if (id == null) {
            throw new DatosInvalidos("El obrero debe tener un capataz");
        }
        if (id.equals(propioId)) {
            throw new DatosInvalidos("Un usuario no puede ser su propio capataz");
        }

        UsuarioCuenta capataz = repositorio.buscarPorId(id)
                .orElseThrow(() -> new DatosInvalidos("El capataz indicado no existe"));
        if (capataz.rol() != Rol.CAPATAZ) {
            throw new DatosInvalidos("El capataz indicado no tiene rol CAPATAZ");
        }
        if (!capataz.activo()) {
            throw new DatosInvalidos("El capataz indicado no esta activo");
        }
        return capataz.id();
    }

    private Rol parseRolNuevo(String texto) {
        Rol rol = parseRol(texto);
        if (rol == Rol.ADMIN) {
            throw new DatosInvalidos("El rol debe ser OBRERO, CAPATAZ o SUPERVISOR");
        }
        return rol;
    }

    private Rol parseRol(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new DatosInvalidos("El rol es obligatorio");
        }
        try {
            return Rol.valueOf(texto.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DatosInvalidos("El rol no es valido");
        }
    }

    private String normalizarFiltroRol(String rol) {
        if (rol == null || rol.isBlank()) {
            return null;
        }
        try {
            return Rol.valueOf(rol.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ex) {
            throw new DatosInvalidos("El rol del filtro no es valido");
        }
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private String nuevoId() {
        String sufijo = UUID.randomUUID().toString().replace("-", "")
                .substring(0, 12)
                .toUpperCase(Locale.ROOT);
        return "USR-" + sufijo;
    }

    private String generarClaveTemporal() {
        StringBuilder clave = new StringBuilder(LARGO_CLAVE_TEMPORAL);
        for (int i = 0; i < LARGO_CLAVE_TEMPORAL; i++) {
            clave.append(ALFABETO_TEMPORAL[aleatorio.nextInt(ALFABETO_TEMPORAL.length)]);
        }
        return clave.toString();
    }
}
