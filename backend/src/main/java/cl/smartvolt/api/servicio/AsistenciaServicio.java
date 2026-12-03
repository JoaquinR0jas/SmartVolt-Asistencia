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
import cl.smartvolt.api.modelo.Asistencia;
import cl.smartvolt.api.modelo.Rol;
import cl.smartvolt.api.modelo.Usuario;
import cl.smartvolt.api.repositorio.AsistenciaRepositorio;

/**
 * Reglas de negocio de las marcas de asistencia.
 */
@Service
public class AsistenciaServicio {

    private static final Set<String> TIPOS = Set.of("CHECK_IN", "CHECK_OUT");

    private final AsistenciaRepositorio repositorio;

    public AsistenciaServicio(AsistenciaRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * ADMIN y SUPERVISOR pueden consultar cualquier faena. CAPATAZ solo su
     * faena y OBRERO solo sus propias marcas, aunque pida otro workerId.
     */
    public List<Asistencia> listar(Usuario actor, String siteId, String workerId) {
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
            // Un obrero nunca puede leer las marcas de otro trabajador.
            trabajador = actor.id();
        }

        return repositorio.listar(sitio, trabajador);
    }

    /**
     * Cualquier usuario autenticado puede marcar, pero el trabajador y la faena
     * salen del token. El cuerpo solo aporta los datos de la marca.
     */
    public Asistencia crear(Usuario actor, Asistencia datos) {
        if (actor == null) {
            throw new NoAutorizado("Debe iniciar sesion");
        }
        if (datos == null) {
            throw new DatosInvalidos("El cuerpo de la asistencia es obligatorio");
        }

        String siteId = actor.faenaId();
        if (siteId == null || siteId.isBlank()) {
            throw new DatosInvalidos("El usuario no tiene faena asignada");
        }

        String tipo = datos.type() == null
                ? ""
                : datos.type().trim().toUpperCase(Locale.ROOT);
        if (tipo.isEmpty()) {
            throw new DatosInvalidos("El tipo de marca es obligatorio");
        }
        if (!TIPOS.contains(tipo)) {
            throw new DatosInvalidos("El tipo de marca debe ser CHECK_IN o CHECK_OUT");
        }

        if (datos.timestampMillis() <= 0) {
            throw new DatosInvalidos("El timestampMillis es obligatorio");
        }
        if (datos.syncState() == null || datos.syncState().isBlank()) {
            throw new DatosInvalidos("El syncState es obligatorio");
        }
        if ((datos.latitude() == null) != (datos.longitude() == null)) {
            throw new DatosInvalidos("La latitud y la longitud deben venir juntas");
        }
        if (datos.latitude() != null
                && (datos.latitude() < -90 || datos.latitude() > 90)) {
            throw new DatosInvalidos("La latitud debe estar entre -90 y 90");
        }
        if (datos.longitude() != null
                && (datos.longitude() < -180 || datos.longitude() > 180)) {
            throw new DatosInvalidos("La longitud debe estar entre -180 y 180");
        }

        Asistencia asistencia = new Asistencia(
                datos.id(),
                actor.id(),
                siteId,
                datos.timestampMillis(),
                tipo,
                datos.latitude(),
                datos.longitude(),
                datos.accuracyMeters(),
                datos.beaconId(),
                datos.rssi(),
                datos.mockSignal(),
                datos.syncState()
        );

        if (asistencia.id() == null || asistencia.id().isBlank()) {
            throw new DatosInvalidos("El id de la asistencia es obligatorio");
        }
        if (repositorio.existeId(asistencia.id())) {
            throw new Conflicto("La asistencia ya existe");
        }

        try {
            repositorio.insertar(asistencia);
        } catch (DataIntegrityViolationException ex) {
            // Otra peticion pudo insertar el mismo id entre la comprobacion y el INSERT.
            throw new Conflicto("La asistencia ya existe");
        }
        return asistencia;
    }
}
