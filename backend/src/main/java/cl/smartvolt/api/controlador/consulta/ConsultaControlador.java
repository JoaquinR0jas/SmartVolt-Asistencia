package cl.smartvolt.api.controlador.consulta;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.dto.asistencia.AsistenciaVista;
import cl.smartvolt.api.dto.intento.IntentoVista;
import cl.smartvolt.api.dto.solicitud.SolicitudVista;
import cl.smartvolt.api.repositorio.vista.VistaRepositorio;

/**
 * Vistas JSON de solo lectura para revisar datos desde el navegador.
 *
 * GET /api/asistencias, GET /api/intentos y GET /api/solicitudes agregan el
 * nombre del trabajador y la fecha legible en hora de Chile. Los filtros
 * siteId y workerId son opcionales.
 */
@RestController
@RequestMapping("/api")
public class ConsultaControlador {

    private final VistaRepositorio vistas;

    public ConsultaControlador(VistaRepositorio vistas) {
        this.vistas = vistas;
    }

    @GetMapping("/asistencias")
    public List<AsistenciaVista> asistencias(
            @RequestParam(required = false) String siteId,
            @RequestParam(required = false) String workerId,
            @RequestParam(required = false) Integer limit) {
        return vistas.listarAsistencias(siteId, workerId, limit);
    }

    @GetMapping("/solicitudes")
    public List<SolicitudVista> solicitudes(
            @RequestParam(required = false) String siteId,
            @RequestParam(required = false) String workerId,
            @RequestParam(required = false) Integer limit) {
        return vistas.listarSolicitudes(siteId, workerId, limit);
    }

    @GetMapping("/intentos")
    public List<IntentoVista> intentos(
            @RequestParam(required = false) String siteId,
            @RequestParam(required = false) String workerId,
            @RequestParam(required = false) Integer limit) {
        return vistas.listarIntentos(siteId, workerId, limit);
    }
}
