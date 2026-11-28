package cl.smartvolt.api.servicio;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import cl.smartvolt.api.error.Conflicto;
import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.modelo.Asistencia;
import cl.smartvolt.api.repositorio.AsistenciaRepositorio;

/**
 * Reglas de negocio de las marcas de asistencia.
 */
@Service
public class AsistenciaServicio {

    private final AsistenciaRepositorio repositorio;

    public AsistenciaServicio(AsistenciaRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    public List<Asistencia> listar(String siteId, String workerId) {
        return repositorio.listar(siteId, workerId);
    }

    public Asistencia crear(Asistencia asistencia) {
        if (asistencia == null) {
            throw new DatosInvalidos("El cuerpo de la asistencia es obligatorio");
        }
        if (asistencia.id() == null || asistencia.id().isBlank()) {
            throw new DatosInvalidos("El id de la asistencia es obligatorio");
        }
        if (asistencia.workerId() == null || asistencia.workerId().isBlank()) {
            throw new DatosInvalidos("El workerId es obligatorio");
        }
        if (asistencia.siteId() == null || asistencia.siteId().isBlank()) {
            throw new DatosInvalidos("El siteId es obligatorio");
        }
        if (asistencia.timestampMillis() <= 0) {
            throw new DatosInvalidos("El timestampMillis es obligatorio");
        }
        if (asistencia.type() == null || asistencia.type().isBlank()) {
            throw new DatosInvalidos("El tipo de marca es obligatorio");
        }
        if (asistencia.syncState() == null || asistencia.syncState().isBlank()) {
            throw new DatosInvalidos("El syncState es obligatorio");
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
