package cl.smartvolt.api.controlador.sincronizacion;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.smartvolt.api.dto.faena.FaenaSolicitud;
import cl.smartvolt.api.modelo.asistencia.Asistencia;
import cl.smartvolt.api.modelo.faena.Faena;
import cl.smartvolt.api.modelo.intento.IntentoAsistencia;
import cl.smartvolt.api.modelo.solicitud.SolicitudHoraExtra;
import cl.smartvolt.api.modelo.usuario.Usuario;
import cl.smartvolt.api.servicio.sincronizacion.SincronizacionServicio;
import cl.smartvolt.api.servicio.usuario.UsuarioServicio;

/**
 * Endpoints usados por la app para subir los datos guardados sin conexion.
 * Son publicos: el backend ya no autentica usuarios ni recibe tokens.
 */
@RestController
@RequestMapping("/api/sync")
public class SincronizacionControlador {

    private final SincronizacionServicio servicio;
    private final UsuarioServicio usuarioServicio;

    public SincronizacionControlador(SincronizacionServicio servicio, UsuarioServicio usuarioServicio) {
        this.servicio = servicio;
        this.usuarioServicio = usuarioServicio;
    }

    /**
     * POST /api/sync/usuarios: recibe perfiles saneados (sin claves) y hace
     * upsert por id. Reenviar el mismo lote no duplica filas.
     */
    @PostMapping("/usuarios")
    public Map<String, Integer> usuarios(@RequestBody List<Usuario> lote) {
        return usuarioServicio.sincronizar(lote);
    }

    /**
     * POST /api/sync/marcas: recibe un lote de asistencias y responde cuantas
     * llegaron. Repetir el mismo lote no duplica filas.
     */
    @PostMapping("/marcas")
    public Map<String, Integer> marcas(@RequestBody List<Asistencia> marcas) {
        return servicio.sincronizarMarcas(marcas);
    }

    /**
     * POST /api/sync/intentos: recibe un lote de intentos fallidos y responde
     * cuantos llegaron. Repetir el mismo lote no duplica filas.
     */
    @PostMapping("/intentos")
    public Map<String, Integer> intentos(@RequestBody List<IntentoAsistencia> intentos) {
        return servicio.sincronizarIntentos(intentos);
    }

    /**
     * POST /api/sync/solicitudes: recibe un lote de solicitudes de horas extra
     * y responde cuantas llegaron.
     */
    @PostMapping("/solicitudes")
    public Map<String, Integer> solicitudes(@RequestBody List<SolicitudHoraExtra> solicitudes) {
        return servicio.sincronizarSolicitudes(solicitudes);
    }

    /**
     * PUT /api/sync/faena: guarda la faena completa enviada por la app y
     * devuelve la version que quedo almacenada.
     */
    @PutMapping("/faena")
    public Faena faena(@RequestBody FaenaSolicitud faena) {
        return servicio.guardarFaena(faena);
    }
}
