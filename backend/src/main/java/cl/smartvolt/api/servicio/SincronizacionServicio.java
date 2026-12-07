package cl.smartvolt.api.servicio;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import cl.smartvolt.api.dto.FaenaSolicitud;
import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.modelo.Asistencia;
import cl.smartvolt.api.modelo.Faena;
import cl.smartvolt.api.modelo.IntentoAsistencia;
import cl.smartvolt.api.modelo.SolicitudHoraExtra;
import cl.smartvolt.api.repositorio.AsistenciaRepositorio;
import cl.smartvolt.api.repositorio.IntentoAsistenciaRepositorio;
import cl.smartvolt.api.repositorio.SolicitudRepositorio;

/**
 * Sincronizacion de los datos que la app guardo sin conexion.
 * Cada lote se valida antes de guardarse y se inserta con INSERT OR IGNORE,
 * de modo que reenviar el mismo lote no genera duplicados ni errores.
 */
@Service
public class SincronizacionServicio {

    private final AsistenciaRepositorio asistencias;
    private final IntentoAsistenciaRepositorio intentos;
    private final SolicitudRepositorio solicitudes;
    private final FaenaServicio faenas;

    public SincronizacionServicio(
            AsistenciaRepositorio asistencias,
            IntentoAsistenciaRepositorio intentos,
            SolicitudRepositorio solicitudes,
            FaenaServicio faenas) {
        this.asistencias = asistencias;
        this.intentos = intentos;
        this.solicitudes = solicitudes;
        this.faenas = faenas;
    }

    /**
     * Guarda las marcas del lote y devuelve cuantas se recibieron. Las filas
     * que ya existian por id se ignoran.
     */
    public Map<String, Integer> sincronizarMarcas(List<Asistencia> marcas) {
        if (marcas == null) {
            throw new DatosInvalidos("El lote de marcas es obligatorio");
        }
        for (Asistencia marca : marcas) {
            validarMarca(marca);
        }
        for (Asistencia marca : marcas) {
            asistencias.insertarSiNoExiste(marca);
        }
        return Map.of("recibidas", marcas.size());
    }

    /**
     * Guarda los intentos fallidos del lote y devuelve cuantos se recibieron.
     * La clave primaria es id, asi que un reenvio no duplica.
     */
    public Map<String, Integer> sincronizarIntentos(List<IntentoAsistencia> lote) {
        if (lote == null) {
            throw new DatosInvalidos("El lote de intentos es obligatorio");
        }
        for (IntentoAsistencia intento : lote) {
            validarIntento(intento);
        }
        for (IntentoAsistencia intento : lote) {
            intentos.insertarSiNoExiste(intento);
        }
        return Map.of("recibidas", lote.size());
    }

    /**
     * Guarda las solicitudes del lote y devuelve cuantas se recibieron. La
     * clave primaria es approvalId, asi que un reenvio no duplica.
     */
    public Map<String, Integer> sincronizarSolicitudes(List<SolicitudHoraExtra> lote) {
        if (lote == null) {
            throw new DatosInvalidos("El lote de solicitudes es obligatorio");
        }
        for (SolicitudHoraExtra solicitud : lote) {
            validarSolicitud(solicitud);
        }
        for (SolicitudHoraExtra solicitud : lote) {
            solicitudes.insertarSiNoExiste(solicitud);
        }
        return Map.of("recibidas", lote.size());
    }

    /**
     * Reutiliza FaenaServicio para validar y conservar la regla de que la
     * version del perimetro no baja. El siteId viene dentro del cuerpo.
     */
    public Faena guardarFaena(FaenaSolicitud faena) {
        if (faena == null) {
            throw new DatosInvalidos("El cuerpo de la faena es obligatorio");
        }
        if (faena.siteId() == null || faena.siteId().isBlank()) {
            throw new DatosInvalidos("El siteId es obligatorio");
        }
        return faenas.guardar(faena.siteId().trim(), faena);
    }

    /**
     * Una marca necesita su id y los datos minimos para poder mostrarse en el
     * historial. GPS, baliza y senal son opcionales.
     */
    private void validarMarca(Asistencia marca) {
        if (marca == null) {
            throw new DatosInvalidos("La marca no puede ser nula");
        }
        if (marca.id() == null || marca.id().isBlank()) {
            throw new DatosInvalidos("El id de la marca es obligatorio");
        }
        if (marca.workerId() == null || marca.workerId().isBlank()) {
            throw new DatosInvalidos("El workerId de la marca es obligatorio");
        }
        if (marca.siteId() == null || marca.siteId().isBlank()) {
            throw new DatosInvalidos("El siteId de la marca es obligatorio");
        }
        if (marca.timestampMillis() <= 0) {
            throw new DatosInvalidos("El timestampMillis de la marca es obligatorio");
        }
        if (marca.type() == null || marca.type().isBlank()) {
            throw new DatosInvalidos("El tipo de la marca es obligatorio");
        }
        if (marca.syncState() == null || marca.syncState().isBlank()) {
            throw new DatosInvalidos("El syncState de la marca es obligatorio");
        }
    }

    /**
     * El intento necesita id, trabajador, faena, hora, tipo y motivo para
     * poder revisarse. Las coordenadas y la baliza son opcionales.
     */
    private void validarIntento(IntentoAsistencia intento) {
        if (intento == null) {
            throw new DatosInvalidos("El intento no puede ser nulo");
        }
        if (intento.id() == null || intento.id().isBlank()) {
            throw new DatosInvalidos("El id del intento es obligatorio");
        }
        if (intento.workerId() == null || intento.workerId().isBlank()) {
            throw new DatosInvalidos("El workerId del intento es obligatorio");
        }
        if (intento.siteId() == null || intento.siteId().isBlank()) {
            throw new DatosInvalidos("El siteId del intento es obligatorio");
        }
        if (intento.timestampMillis() <= 0) {
            throw new DatosInvalidos("El timestampMillis del intento es obligatorio");
        }
        if (intento.type() == null || intento.type().isBlank()) {
            throw new DatosInvalidos("El tipo del intento es obligatorio");
        }
        if (intento.reason() == null || intento.reason().isBlank()) {
            throw new DatosInvalidos("El motivo del intento es obligatorio");
        }
        if (intento.syncState() == null || intento.syncState().isBlank()) {
            throw new DatosInvalidos("El syncState del intento es obligatorio");
        }
    }

    /**
     * La solicitud necesita su approvalId y el trabajador y faena a los que
     * pertenece. El estado lo trae la app.
     */
    private void validarSolicitud(SolicitudHoraExtra solicitud) {
        if (solicitud == null) {
            throw new DatosInvalidos("La solicitud no puede ser nula");
        }
        if (solicitud.approvalId() == null || solicitud.approvalId().isBlank()) {
            throw new DatosInvalidos("El approvalId de la solicitud es obligatorio");
        }
        if (solicitud.workerId() == null || solicitud.workerId().isBlank()) {
            throw new DatosInvalidos("El workerId de la solicitud es obligatorio");
        }
        if (solicitud.siteId() == null || solicitud.siteId().isBlank()) {
            throw new DatosInvalidos("El siteId de la solicitud es obligatorio");
        }
        if (solicitud.status() == null || solicitud.status().isBlank()) {
            throw new DatosInvalidos("El estado de la solicitud es obligatorio");
        }
    }
}
