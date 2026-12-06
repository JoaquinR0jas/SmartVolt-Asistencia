package cl.smartvolt.api.servicio;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import cl.smartvolt.api.error.Conflicto;
import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.error.NoAutorizado;
import cl.smartvolt.api.error.Prohibido;
import cl.smartvolt.api.error.RecursoNoEncontrado;
import cl.smartvolt.api.modelo.DecisionSolicitud;
import cl.smartvolt.api.modelo.Rol;
import cl.smartvolt.api.modelo.SolicitudHoraExtra;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.repositorio.SolicitudRepositorio;

/**
 * Reglas de negocio de las solicitudes de horas extra.
 */
@Service
public class SolicitudServicio {

    private static final Set<String> DECISIONES = Set.of("APROBADA", "RECHAZADA");

    private final SolicitudRepositorio repositorio;

    public SolicitudServicio(SolicitudRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * ADMIN y SUPERVISOR pueden consultar cualquier faena. CAPATAZ solo su
     * faena y OBRERO solo sus propias solicitudes.
     */
    public List<SolicitudHoraExtra> listar(Usuario actor, String siteId, String workerId) {
        if (actor == null) {
            throw new NoAutorizado("Debe iniciar sesion");
        }

        String sitio = siteId;
        String trabajador = workerId;

        if (actor.rol() == Rol.CAPATAZ) {
            sitio = actor.faenaId();
            if (sitio == null || sitio.isBlank()) {
                throw new Prohibido("El capataz no tiene faena asignada");
            }
        } else if (actor.rol() == Rol.OBRERO) {
            // Un obrero nunca puede leer las solicitudes de otro trabajador.
            trabajador = actor.id();
        }

        return repositorio.listar(sitio, trabajador);
    }

    /**
     * Solo un OBRERO crea solicitudes. El trabajador y la faena salen del token
     * y la solicitud nace siempre PENDIENTE, sin aprobador.
     */
    public SolicitudHoraExtra crear(Usuario actor, SolicitudHoraExtra datos) {
        if (actor == null) {
            throw new NoAutorizado("Debe iniciar sesion");
        }
        if (actor.rol() != Rol.OBRERO) {
            throw new Prohibido("Solo un obrero puede crear solicitudes");
        }
        if (datos == null) {
            throw new DatosInvalidos("El cuerpo de la solicitud es obligatorio");
        }
        if (actor.faenaId() == null || actor.faenaId().isBlank()) {
            throw new DatosInvalidos("El usuario no tiene faena asignada");
        }
        if (datos.approvalId() == null || datos.approvalId().isBlank()) {
            throw new DatosInvalidos("El approvalId es obligatorio");
        }
        if (datos.dateMillis() <= 0 || datos.authorizedStartMillis() <= 0) {
            throw new DatosInvalidos("La fecha y el inicio autorizado son obligatorios");
        }
        if (datos.authorizedEndMillis() <= datos.authorizedStartMillis()) {
            throw new DatosInvalidos("El fin autorizado debe ser posterior al inicio");
        }
        if (datos.createdAtMillis() <= 0) {
            throw new DatosInvalidos("El createdAtMillis es obligatorio");
        }

        SolicitudHoraExtra solicitud = new SolicitudHoraExtra(
                datos.approvalId(),
                actor.id(),
                actor.faenaId(),
                datos.dateMillis(),
                datos.authorizedStartMillis(),
                datos.authorizedEndMillis(),
                "ADMIN",
                "",
                "PENDIENTE",
                datos.reason(),
                null,
                datos.createdAtMillis()
        );

        if (repositorio.existeId(solicitud.approvalId())) {
            throw new Conflicto("La solicitud ya existe");
        }

        try {
            repositorio.insertar(solicitud);
        } catch (DataIntegrityViolationException ex) {
            throw new Conflicto("La solicitud ya existe");
        }
        return solicitud;
    }

    /**
     * Solo ADMIN decide, solo desde PENDIENTE a APROBADA o RECHAZADA y nunca su
     * propia solicitud. El aprobador sale del token, no del cuerpo.
     */
    public SolicitudHoraExtra actualizar(
            Usuario actor, String approvalId, DecisionSolicitud decision) {
        if (actor == null) {
            throw new NoAutorizado("Debe iniciar sesion");
        }
        if (actor.rol() != Rol.ADMIN) {
            throw new Prohibido("Solo un administrador puede decidir solicitudes");
        }
        if (decision == null) {
            throw new DatosInvalidos("El cuerpo de la decision es obligatorio");
        }

        String estado = decision.status() == null
                ? ""
                : decision.status().trim().toUpperCase(Locale.ROOT);
        if (!DECISIONES.contains(estado)) {
            throw new DatosInvalidos("La solicitud solo se puede aprobar o rechazar");
        }

        SolicitudHoraExtra actual = repositorio.buscar(approvalId)
                .orElseThrow(() -> new RecursoNoEncontrado("La solicitud no existe"));

        if (!"PENDIENTE".equals(actual.status())) {
            throw new Conflicto("La solicitud ya fue decidida");
        }
        if (actor.id().equals(actual.workerId())) {
            throw new Prohibido("No puede decidir su propia solicitud");
        }

        int filas = repositorio.actualizarDecision(
                approvalId, estado, actor.id(), decision.decisionNote(), "ADMIN");
        if (filas == 0) {
            // Otro ADMIN la decidio entre la lectura y el UPDATE.
            throw new Conflicto("La solicitud ya fue decidida");
        }

        return repositorio.buscar(approvalId)
                .orElseThrow(() -> new RecursoNoEncontrado("La solicitud no existe"));
    }
}
