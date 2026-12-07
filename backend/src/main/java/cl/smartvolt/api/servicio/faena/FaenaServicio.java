package cl.smartvolt.api.servicio.faena;

import org.springframework.stereotype.Service;

import cl.smartvolt.api.dto.faena.FaenaSolicitud;
import cl.smartvolt.api.error.Conflicto;
import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.error.RecursoNoEncontrado;
import cl.smartvolt.api.modelo.faena.Faena;
import cl.smartvolt.api.repositorio.faena.FaenaRepositorio;

/**
 * Reglas de negocio de las faenas.
 */
@Service
public class FaenaServicio {

    private final FaenaRepositorio repositorio;

    public FaenaServicio(FaenaRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * Busca la faena o lanza 404 si el siteId no existe.
     */
    public Faena obtener(String siteId) {
        return repositorio.buscar(siteId)
                .orElseThrow(() -> new RecursoNoEncontrado("La faena no existe"));
    }

    /**
     * Guarda o reemplaza la faena. La version del perimetro nunca baja: si el
     * cuerpo trae una version menor se responde 409 y no se toca nada. Si trae
     * la misma o una mayor, se guardan los datos nuevos.
     */
    public Faena guardar(String siteId, FaenaSolicitud datos) {
        if (siteId == null || siteId.isBlank()) {
            throw new DatosInvalidos("El siteId es obligatorio");
        }
        siteId = siteId.trim();
        if (datos == null) {
            throw new DatosInvalidos("El cuerpo de la faena es obligatorio");
        }
        if (datos.name() == null || datos.name().isBlank()) {
            throw new DatosInvalidos("El nombre de la faena es obligatorio");
        }
        if (datos.address() == null || datos.address().isBlank()) {
            throw new DatosInvalidos("La direccion de la faena es obligatoria");
        }
        if (datos.latitude() == null || datos.longitude() == null) {
            throw new DatosInvalidos("La latitud y la longitud son obligatorias");
        }
        if (!Double.isFinite(datos.latitude())
                || datos.latitude() < -90 || datos.latitude() > 90) {
            throw new DatosInvalidos("La latitud debe estar entre -90 y 90");
        }
        if (!Double.isFinite(datos.longitude())
                || datos.longitude() < -180 || datos.longitude() > 180) {
            throw new DatosInvalidos("La longitud debe estar entre -180 y 180");
        }
        if (datos.radiusMeters() == null || datos.radiusMeters() <= 0) {
            throw new DatosInvalidos("El radio debe ser mayor que cero");
        }
        if (datos.perimeterVersion() == null || datos.perimeterVersion() <= 0) {
            throw new DatosInvalidos("La version del perimetro debe ser mayor que cero");
        }
        if (datos.active() == null) {
            throw new DatosInvalidos("El estado active es obligatorio");
        }

        Faena faena = new Faena(
                siteId,
                datos.name().trim(),
                datos.address().trim(),
                datos.latitude(),
                datos.longitude(),
                datos.radiusMeters(),
                datos.perimeterVersion(),
                datos.active()
        );
        // El UPDATE condicional es atomico y cierra la carrera entre dos PUT:
        // si otro guardo una version mayor, esta escritura no pisa ese dato.
        if (repositorio.guardarSiVersionNoBaja(faena) == 0) {
            throw new Conflicto("La version del perimetro no puede ser menor a la actual");
        }
        return faena;
    }
}
