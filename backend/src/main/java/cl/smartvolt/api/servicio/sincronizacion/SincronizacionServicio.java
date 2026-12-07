package cl.smartvolt.api.servicio.sincronizacion;

import cl.smartvolt.api.servicio.faena.FaenaServicio;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.smartvolt.api.dto.faena.FaenaSolicitud;
import cl.smartvolt.api.error.DatosInvalidos;
import cl.smartvolt.api.modelo.asistencia.Asistencia;
import cl.smartvolt.api.modelo.faena.Faena;
import cl.smartvolt.api.modelo.intento.IntentoAsistencia;
import cl.smartvolt.api.modelo.solicitud.SolicitudHoraExtra;
import cl.smartvolt.api.repositorio.asistencia.AsistenciaRepositorio;
import cl.smartvolt.api.repositorio.intento.IntentoAsistenciaRepositorio;
import cl.smartvolt.api.repositorio.solicitud.SolicitudRepositorio;

/**
 * Sincronizacion de los datos que la app guardo sin conexion.
 * Cada lote se valida antes de guardarse y se inserta de forma idempotente,
 * de modo que reenviar el mismo lote no genera duplicados ni errores.
 */
@Service
public class SincronizacionServicio {

    private static final Set<String> TIPOS_MARCA = Set.of("CHECK_IN", "CHECK_OUT");
    private static final Set<String> ESTADOS_SYNC = Set.of("PENDIENTE", "SINCRONIZADA");
    private static final Set<String> ESTADOS_SOLICITUD =
            Set.of("PENDIENTE", "APROBADA", "RECHAZADA", "CANCELADA");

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
    @Transactional
    public Map<String, Integer> sincronizarMarcas(List<Asistencia> marcas) {
        if (marcas == null) {
            throw new DatosInvalidos("El lote de marcas es obligatorio");
        }
        if (marcas.isEmpty()) {
            throw new DatosInvalidos("El lote de marcas no puede estar vacio");
        }

        List<Asistencia> saneadas = new ArrayList<>(marcas.size());
        Set<String> ids = new HashSet<>();
        for (Asistencia marca : marcas) {
            Asistencia saneada = sanear(marca);
            validarMarca(saneada);
            if (!ids.add(saneada.id())) {
                throw new DatosInvalidos(
                        "El id de la marca esta repetido en el lote: " + saneada.id());
            }
            saneadas.add(saneada);
        }
        for (Asistencia marca : saneadas) {
            asistencias.insertarSiNoExiste(marca);
        }
        return Map.of("recibidas", saneadas.size());
    }

    /**
     * Guarda los intentos fallidos del lote y devuelve cuantos se recibieron.
     * La clave primaria es id, asi que un reenvio no duplica.
     */
    @Transactional
    public Map<String, Integer> sincronizarIntentos(List<IntentoAsistencia> lote) {
        if (lote == null) {
            throw new DatosInvalidos("El lote de intentos es obligatorio");
        }
        if (lote.isEmpty()) {
            throw new DatosInvalidos("El lote de intentos no puede estar vacio");
        }

        List<IntentoAsistencia> saneados = new ArrayList<>(lote.size());
        Set<String> ids = new HashSet<>();
        for (IntentoAsistencia intento : lote) {
            IntentoAsistencia saneado = sanear(intento);
            validarIntento(saneado);
            if (!ids.add(saneado.id())) {
                throw new DatosInvalidos(
                        "El id del intento esta repetido en el lote: " + saneado.id());
            }
            saneados.add(saneado);
        }
        for (IntentoAsistencia intento : saneados) {
            intentos.insertarSiNoExiste(intento);
        }
        return Map.of("recibidas", saneados.size());
    }

    /**
     * Guarda las solicitudes del lote y devuelve cuantas se recibieron. La
     * clave primaria es approvalId; un reenvio actualiza el estado en vez de
     * duplicar, porque la app tambien reenvia las decisiones.
     */
    @Transactional
    public Map<String, Integer> sincronizarSolicitudes(List<SolicitudHoraExtra> lote) {
        if (lote == null) {
            throw new DatosInvalidos("El lote de solicitudes es obligatorio");
        }
        if (lote.isEmpty()) {
            throw new DatosInvalidos("El lote de solicitudes no puede estar vacio");
        }

        List<SolicitudHoraExtra> saneadas = new ArrayList<>(lote.size());
        Set<String> ids = new HashSet<>();
        for (SolicitudHoraExtra solicitud : lote) {
            SolicitudHoraExtra saneada = sanear(solicitud);
            validarSolicitud(saneada);
            if (!ids.add(saneada.approvalId())) {
                throw new DatosInvalidos(
                        "El approvalId de la solicitud esta repetido en el lote: "
                                + saneada.approvalId());
            }
            saneadas.add(saneada);
        }
        for (SolicitudHoraExtra solicitud : saneadas) {
            solicitudes.insertarSiNoExiste(solicitud);
        }
        return Map.of("recibidas", saneadas.size());
    }

    /**
     * Reutiliza FaenaServicio para validar y conservar la regla de que la
     * version del perimetro no baja. El siteId viene dentro del cuerpo.
     */
    @Transactional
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
        if (!TIPOS_MARCA.contains(marca.type())) {
            throw new DatosInvalidos("El tipo de la marca no es valido");
        }
        if (marca.syncState() == null || marca.syncState().isBlank()) {
            throw new DatosInvalidos("El syncState de la marca es obligatorio");
        }
        if (!ESTADOS_SYNC.contains(marca.syncState())) {
            throw new DatosInvalidos("El syncState de la marca no es valido");
        }
        validarCoordenadas(
                marca.latitude(), marca.longitude(), marca.accuracyMeters(), "marca");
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
        if (!TIPOS_MARCA.contains(intento.type())) {
            throw new DatosInvalidos("El tipo del intento no es valido");
        }
        if (intento.reason() == null || intento.reason().isBlank()) {
            throw new DatosInvalidos("El motivo del intento es obligatorio");
        }
        if (intento.syncState() == null || intento.syncState().isBlank()) {
            throw new DatosInvalidos("El syncState del intento es obligatorio");
        }
        if (!ESTADOS_SYNC.contains(intento.syncState())) {
            throw new DatosInvalidos("El syncState del intento no es valido");
        }
        validarCoordenadas(
                intento.latitude(), intento.longitude(), intento.accuracyMeters(), "intento");
    }

    /**
     * La solicitud necesita su approvalId y el trabajador y faena a los que
     * pertenece. Tambien se validan sus fechas y su estado.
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
        if (!ESTADOS_SOLICITUD.contains(solicitud.status())) {
            throw new DatosInvalidos("El estado de la solicitud no es valido");
        }
        if (solicitud.approverRole() == null || solicitud.approverRole().isBlank()) {
            throw new DatosInvalidos("El rol del aprobador es obligatorio");
        }
        if (solicitud.approverId() == null) {
            throw new DatosInvalidos("El aprobador de la solicitud es obligatorio");
        }
        if (solicitud.dateMillis() <= 0) {
            throw new DatosInvalidos("La fecha de la solicitud es obligatoria");
        }
        if (solicitud.authorizedStartMillis() <= 0
                || solicitud.authorizedEndMillis() <= 0) {
            throw new DatosInvalidos("El horario autorizado de la solicitud es obligatorio");
        }
        if (solicitud.authorizedEndMillis() <= solicitud.authorizedStartMillis()) {
            throw new DatosInvalidos(
                    "La hora de termino debe ser mayor que la hora de inicio");
        }
        if (solicitud.createdAtMillis() <= 0) {
            throw new DatosInvalidos("La fecha de creacion de la solicitud es obligatoria");
        }
    }

    private void validarCoordenadas(
            Double latitude, Double longitude, Double accuracyMeters, String etiqueta) {
        if ((latitude == null) != (longitude == null)) {
            throw new DatosInvalidos(
                    "La " + etiqueta + " debe enviar latitud y longitud juntas");
        }
        if (latitude != null) {
            if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
                throw new DatosInvalidos("La latitud de la " + etiqueta + " no es valida");
            }
            if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
                throw new DatosInvalidos("La longitud de la " + etiqueta + " no es valida");
            }
        }
        if (accuracyMeters != null
                && (!Double.isFinite(accuracyMeters) || accuracyMeters < 0)) {
            throw new DatosInvalidos("La precision de la " + etiqueta + " no es valida");
        }
    }

    private Asistencia sanear(Asistencia marca) {
        if (marca == null) {
            return null;
        }
        return new Asistencia(
                texto(marca.id()),
                texto(marca.workerId()),
                texto(marca.siteId()),
                marca.timestampMillis(),
                textoMayusculas(marca.type()),
                marca.latitude(),
                marca.longitude(),
                marca.accuracyMeters(),
                textoNulo(marca.beaconId()),
                marca.rssi(),
                marca.mockSignal(),
                textoMayusculas(marca.syncState())
        );
    }

    private IntentoAsistencia sanear(IntentoAsistencia intento) {
        if (intento == null) {
            return null;
        }
        return new IntentoAsistencia(
                texto(intento.id()),
                texto(intento.workerId()),
                texto(intento.siteId()),
                intento.timestampMillis(),
                textoMayusculas(intento.type()),
                texto(intento.reason()),
                intento.latitude(),
                intento.longitude(),
                intento.accuracyMeters(),
                textoNulo(intento.beaconId()),
                textoMayusculas(intento.syncState())
        );
    }

    private SolicitudHoraExtra sanear(SolicitudHoraExtra solicitud) {
        if (solicitud == null) {
            return null;
        }
        return new SolicitudHoraExtra(
                texto(solicitud.approvalId()),
                texto(solicitud.workerId()),
                texto(solicitud.siteId()),
                solicitud.dateMillis(),
                solicitud.authorizedStartMillis(),
                solicitud.authorizedEndMillis(),
                textoMayusculas(solicitud.approverRole()),
                texto(solicitud.approverId()),
                textoMayusculas(solicitud.status()),
                textoNulo(solicitud.reason()),
                textoNulo(solicitud.decisionNote()),
                solicitud.createdAtMillis()
        );
    }

    private String texto(String valor) {
        return valor == null ? null : valor.trim();
    }

    private String textoMayusculas(String valor) {
        return valor == null ? null : valor.trim().toUpperCase(Locale.ROOT);
    }

    private String textoNulo(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
