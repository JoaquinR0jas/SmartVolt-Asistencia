package cl.smartvolt.api.servicio;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import cl.smartvolt.api.dto.LoginRespuesta;
import cl.smartvolt.api.dto.LoginSolicitud;
import cl.smartvolt.api.error.NoAutorizado;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.modelo.UsuarioCuenta;
import cl.smartvolt.api.repositorio.UsuarioRepositorio;

/**
 * Login, logout y resolucion del token Bearer.
 *
 * Las sesiones viven en memoria (ConcurrentHashMap). Es suficiente para la demo:
 * al reiniciar el backend los tokens se pierden y hay que volver a iniciar sesion.
 */
@Service
public class AutenticacionServicio {

    private static final String ERROR_CREDENCIALES = "Correo o clave incorrectos";

    private record Sesion(String usuarioId, long expiraMillis) {
    }

    private final UsuarioRepositorio repositorio;
    private final PasswordEncoder encoder;
    private final long duracionMillis;
    private final ConcurrentHashMap<String, Sesion> sesiones = new ConcurrentHashMap<>();

    public AutenticacionServicio(
            UsuarioRepositorio repositorio,
            PasswordEncoder encoder,
            @Value("${smartvolt.sesion-horas:12}") long horasSesion) {
        this.repositorio = repositorio;
        this.encoder = encoder;
        this.duracionMillis = Math.max(1, horasSesion) * 60L * 60L * 1000L;
    }

    /**
     * Valida correo y clave contra la base y devuelve un token nuevo.
     * El mensaje de error es generico a proposito, para no decir si el correo
     * existe o si la clave esta mala.
     */
    public LoginRespuesta iniciarSesion(LoginSolicitud solicitud) {
        String correo = solicitud == null ? null : normalizarCorreo(solicitud.correo());
        String clave = solicitud == null ? null : solicitud.clave();
        if (correo == null || correo.isBlank() || clave == null || clave.isBlank()) {
            throw new NoAutorizado(ERROR_CREDENCIALES);
        }

        UsuarioCuenta cuenta = repositorio.buscarPorCorreo(correo)
                .filter(UsuarioCuenta::activo)
                .orElseThrow(() -> new NoAutorizado(ERROR_CREDENCIALES));

        if (!encoder.matches(clave, cuenta.claveHash())) {
            throw new NoAutorizado(ERROR_CREDENCIALES);
        }

        return abrirSesion(cuenta);
    }

    /**
     * Crea un token para una cuenta ya validada. Se usa en login y al terminar
     * el registro publico, para que la app quede con sesion iniciada.
     */
    public LoginRespuesta abrirSesion(UsuarioCuenta cuenta) {
        if (cuenta == null) {
            throw new NoAutorizado(ERROR_CREDENCIALES);
        }
        limpiarSesionesExpiradas();
        String token = UUID.randomUUID().toString();
        sesiones.put(token, new Sesion(cuenta.id(), System.currentTimeMillis() + duracionMillis));
        return new LoginRespuesta(token, cuenta.aUsuario());
    }

    /**
     * Borra el token del mapa. Si el token ya no existe no pasa nada.
     */
    public void cerrarSesion(String token) {
        if (token != null) {
            sesiones.remove(token);
        }
    }

    /**
     * Cierra todas las sesiones abiertas de un usuario. Se usa cuando cambia o
     * se recupera la clave, para que un token viejo no siga sirviendo.
     */
    public void cerrarSesionesDe(String usuarioId) {
        if (usuarioId == null || usuarioId.isBlank()) {
            return;
        }
        sesiones.entrySet().removeIf(entrada -> usuarioId.equals(entrada.getValue().usuarioId()));
    }

    /**
     * Devuelve el usuario activo asociado al token, o vacio si el token no existe,
     * expiro o el usuario fue dado de baja.
     */
    public Optional<Usuario> usuarioDeToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Sesion sesion = sesiones.get(token);
        if (sesion == null) {
            return Optional.empty();
        }
        if (sesion.expiraMillis() < System.currentTimeMillis()) {
            sesiones.remove(token);
            return Optional.empty();
        }
        return repositorio.buscarPorId(sesion.usuarioId())
                .filter(UsuarioCuenta::activo)
                .map(UsuarioCuenta::aUsuario);
    }

    /**
     * Extrae el token de "Authorization: Bearer <token>". Devuelve null si el
     * encabezado falta o no tiene el formato esperado.
     */
    public static String tokenDeCabecera(String autorizacion) {
        if (autorizacion == null || !autorizacion.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String token = autorizacion.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    /**
     * Deja el correo en minusculas y sin espacios para que el login no dependa
     * de como lo escribio el usuario.
     */
    public static String normalizarCorreo(String correo) {
        return correo == null ? null : correo.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Aprovecha cada login para sacar del mapa los tokens ya vencidos y que no
     * se acumulen para siempre.
     */
    private void limpiarSesionesExpiradas() {
        long ahora = System.currentTimeMillis();
        sesiones.entrySet().removeIf(entrada -> entrada.getValue().expiraMillis() < ahora);
    }
}
