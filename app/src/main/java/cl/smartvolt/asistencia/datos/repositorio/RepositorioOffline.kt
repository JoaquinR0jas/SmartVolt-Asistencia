package cl.smartvolt.asistencia.datos.repositorio

import cl.smartvolt.asistencia.datos.api.ApiService
import cl.smartvolt.asistencia.datos.api.mensajeDeRed
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.local.UsuarioLocal
import cl.smartvolt.asistencia.datos.local.aDominio
import cl.smartvolt.asistencia.datos.local.aLocal
import cl.smartvolt.asistencia.datos.local.aSaneado
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.IntentoAsistencia
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import cl.smartvolt.asistencia.util.Claves
import java.util.UUID
import kotlinx.coroutines.CancellationException

// Repositorio local: toda lectura y escritura pasa por Room. El backend solo se
// usa para sincronizar pendientes cuando WorkManager lo decide.
class RepositorioOffline(
    private val db: AppDatabase,
    private val api: () -> ApiService,
    // Se llama después de guardar una marca, una solicitud o la faena.
    private val encolarSync: () -> Unit = {},
    // Carga la semilla la primera vez que se usa el repositorio.
    private val asegurarSemilla: suspend () -> Unit = {},
    // Si no hay URL configurada, la sincronización termina sin error.
    private val servidorConfigurado: () -> Boolean = { true }
) : Repositorio {

    private val formatoCorreo = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    // Programar WorkManager nunca debe hacer fallar un guardado local. Si el
    // trabajo no se puede encolar, el registro queda igual en Room y pendiente.
    private fun encolarSyncSeguro() {
        runCatching { encolarSync() }
    }

    // LOGIN Y CUENTAS LOCALES

    override suspend fun autenticar(correo: String, clave: String): ResultadoAutenticacion {
        asegurarSemilla()
        val buscado = correo.trim()
        if (buscado.isBlank() || clave.isBlank()) return ResultadoAutenticacion.CredencialesInvalidas
        val local = db.usuarioDao().buscarPorCorreo(buscado)
            ?: return ResultadoAutenticacion.CredencialesInvalidas
        if (!Claves.verificar(clave, local.claveHash)) {
            return ResultadoAutenticacion.CredencialesInvalidas
        }
        if (!local.activo) return ResultadoAutenticacion.CuentaDesactivada
        return ResultadoAutenticacion.Exito(local.aDominio())
    }

    override suspend fun obtenerUsuario(id: String): Usuario? {
        asegurarSemilla()
        return db.usuarioDao().buscarPorId(id)?.aDominio()
    }

    override suspend fun actualizarPerfil(
        id: String,
        nombre: String,
        correo: String,
        clave: String?
    ): Usuario {
        val actual = db.usuarioDao().buscarPorId(id)
            ?: throw IllegalArgumentException("La cuenta no existe en este teléfono.")
        if (!actual.activo) {
            throw IllegalArgumentException("La cuenta está desactivada.")
        }
        val correoNuevo = correo.trim()
        if (!formatoCorreo.matches(correoNuevo)) {
            throw IllegalArgumentException("El correo no tiene un formato válido.")
        }
        val conMismoCorreo = db.usuarioDao().buscarPorCorreo(correoNuevo)
        if (conMismoCorreo != null && conMismoCorreo.id != id) {
            throw IllegalArgumentException("Ese correo ya está registrado.")
        }
        val actualizado = actual.copy(
            nombre = nombre.trim(),
            correo = correoNuevo,
            claveHash = clave?.takeIf { it.isNotBlank() }?.let(Claves::hash) ?: actual.claveHash
        )
        db.usuarioDao().guardar(actualizado)
        encolarSyncSeguro()
        return actualizado.aDominio()
    }

    override suspend fun registrarObrero(
        nombre: String,
        correo: String,
        clave: String,
        capatazId: String?
    ): Usuario {
        asegurarSemilla()
        val correoNuevo = correo.trim()
        if (!formatoCorreo.matches(correoNuevo)) {
            throw IllegalArgumentException("El correo no tiene un formato válido.")
        }
        if (db.usuarioDao().buscarPorCorreo(correoNuevo) != null) {
            throw IllegalArgumentException("Ese correo ya está registrado.")
        }
        val faenaId = db.faenaDao().obtenerActiva()?.siteId ?: Asistencia.SITE_ID
        // El registro público no pide capataz. Si no viene uno válido, se
        // asigna el primer capataz activo de la faena para que el obrero no
        // quede huérfano y aparezca en "Mi cuadrilla".
        val capatazElegido = capatazId?.takeIf { it.isNotBlank() }?.let { id ->
            db.usuarioDao().buscarPorId(id)?.takeIf {
                it.rol == Rol.CAPATAZ.name && it.activo && it.faenaId == faenaId
            }?.id
        } ?: db.usuarioDao().listar().firstOrNull {
            it.rol == Rol.CAPATAZ.name && it.activo && it.faenaId == faenaId
        }?.id
        val local = UsuarioLocal(
            id = "OBR-${UUID.randomUUID().toString().take(8).uppercase()}",
            nombre = nombre.trim(),
            correo = correoNuevo,
            claveHash = Claves.hash(clave),
            rol = Rol.OBRERO.name,
            faenaId = faenaId,
            capatazId = capatazElegido,
            activo = true,
            creadoMillis = System.currentTimeMillis()
        )
        db.usuarioDao().guardar(local)
        encolarSyncSeguro()
        return local.aDominio()
    }

    override suspend fun restablecerClave(id: String, nuevaClave: String): Boolean {
        asegurarSemilla()
        if (nuevaClave.length < 6) return false
        if (db.usuarioDao().buscarPorId(id) == null) return false
        db.usuarioDao().actualizarClave(id, Claves.hash(nuevaClave))
        encolarSyncSeguro()
        return true
    }

    override suspend fun solicitarRecuperacion(correo: String): String {
        asegurarSemilla()
        // No hay servidor de correo en esta etapa. El mensaje es el mismo para
        // no revelar si el correo existe o no.
        db.usuarioDao().buscarPorCorreo(correo.trim())
        return "El administrador debe restablecer tu clave desde la sección Usuarios."
    }

    // FAENA

    override suspend fun obtenerFaena(siteId: String): Faena? {
        asegurarSemilla()
        return db.faenaDao().obtener(siteId)?.aDominio()
    }

    override suspend fun guardarFaena(faena: Faena): Faena {
        db.faenaDao().guardar(faena.aLocal())
        encolarSyncSeguro()
        return faena
    }

    // ASISTENCIAS

    override suspend fun listarAsistencias(
        siteId: String?,
        workerId: String?
    ): List<Asistencia> = db.asistenciaDao().listar(siteId, workerId).map { it.aDominio() }

    override suspend fun guardarAsistencia(asistencia: Asistencia): Asistencia {
        // Toda marca nace pendiente: primero queda en el teléfono.
        val pendiente = asistencia.copy(syncState = Asistencia.PENDING_SYNC)
        db.asistenciaDao().guardar(pendiente.aLocal())
        encolarSyncSeguro()
        return pendiente
    }

    override suspend fun listarIntentos(
        siteId: String?,
        workerId: String?
    ): List<IntentoAsistencia> =
        db.intentoAsistenciaDao().listar(siteId, workerId).map { it.aDominio() }

    override suspend fun guardarIntento(intento: IntentoAsistencia): IntentoAsistencia {
        // Un intento fallido se conserva igual que una marca: nace pendiente y
        // no bloquea el uso offline. WorkManager lo envía cuando haya red.
        val pendiente = intento.copy(syncState = IntentoAsistencia.PENDING_SYNC)
        db.intentoAsistenciaDao().guardar(pendiente.aLocal())
        encolarSyncSeguro()
        return pendiente
    }

    // SOLICITUDES DE HORAS EXTRA

    override suspend fun listarSolicitudes(
        siteId: String?,
        workerId: String?
    ): List<SolicitudHoraExtra> = db.solicitudDao().listar(siteId, workerId).map { it.aDominio() }

    override suspend fun crearSolicitud(solicitud: SolicitudHoraExtra): SolicitudHoraExtra {
        val pendiente = solicitud.copy(syncState = SolicitudHoraExtra.PENDIENTE_SYNC)
        db.solicitudDao().guardar(pendiente.aLocal())
        encolarSyncSeguro()
        return pendiente
    }

    override suspend fun decidirSolicitud(
        approvalId: String,
        estado: String,
        approverId: String,
        nota: String?
    ): SolicitudHoraExtra {
        val actual = db.solicitudDao().obtener(approvalId)
            ?: throw IllegalArgumentException("La solicitud no existe.")
        // Una solicitud ya decidida no se vuelve a aprobar/rechazar. Esto
        // protege contra dos toques seguidos o dos pantallas abiertas.
        if (actual.status != SolicitudHoraExtra.PENDIENTE) {
            throw IllegalArgumentException("La solicitud ya fue decidida.")
        }
        val actualizada = actual.copy(
            status = estado,
            approverId = approverId,
            decisionNote = nota,
            syncState = SolicitudHoraExtra.PENDIENTE_SYNC
        )
        db.solicitudDao().guardar(actualizada)
        encolarSyncSeguro()
        return actualizada.aDominio()
    }

    // USUARIOS

    override suspend fun listarUsuarios(rol: Rol?, capatazId: String?): List<Usuario> {
        asegurarSemilla()
        return db.usuarioDao().listar()
            .map { it.aDominio() }
            .filter { usuario ->
                (rol == null || usuario.rol == rol) &&
                    (capatazId == null || usuario.capatazId == capatazId)
            }
    }

    override suspend fun listarCuadrilla(capatazId: String): List<Usuario> =
        listarUsuarios(rol = Rol.OBRERO, capatazId = capatazId)

    override suspend fun crearUsuario(usuario: NuevoUsuario): Usuario {
        asegurarSemilla()
        val correo = usuario.correo.trim()
        if (!formatoCorreo.matches(correo)) {
            throw IllegalArgumentException("El correo no tiene un formato válido.")
        }
        if (db.usuarioDao().buscarPorCorreo(correo) != null) {
            throw IllegalArgumentException("Ese correo ya está registrado.")
        }
        val rol = runCatching { Rol.valueOf(usuario.rol) }.getOrDefault(Rol.OBRERO)
        val faenaId = db.faenaDao().obtenerActiva()?.siteId ?: Asistencia.SITE_ID
        val local = UsuarioLocal(
            id = "${rol.name.take(3)}-${UUID.randomUUID().toString().take(8).uppercase()}",
            nombre = usuario.nombre.trim(),
            correo = correo,
            claveHash = Claves.hash(usuario.clave),
            rol = rol.name,
            faenaId = faenaId,
            capatazId = if (rol == Rol.OBRERO) usuario.capatazId else null,
            activo = true,
            creadoMillis = System.currentTimeMillis()
        )
        db.usuarioDao().guardar(local)
        encolarSyncSeguro()
        return local.aDominio()
    }

    override suspend fun actualizarUsuario(id: String, cambios: ActualizarUsuario): Usuario {
        val actual = db.usuarioDao().buscarPorId(id)
            ?: throw IllegalArgumentException("El usuario no existe.")
        val correo = cambios.correo.trim()
        if (!formatoCorreo.matches(correo)) {
            throw IllegalArgumentException("El correo no tiene un formato válido.")
        }
        val conMismoCorreo = db.usuarioDao().buscarPorCorreo(correo)
        if (conMismoCorreo != null && conMismoCorreo.id != id) {
            throw IllegalArgumentException("Ese correo ya está registrado.")
        }
        val rol = runCatching { Rol.valueOf(cambios.rol) }
            .getOrElse { throw IllegalArgumentException("El rol no es válido.") }
        val actualizado = actual.copy(
            nombre = cambios.nombre.trim(),
            correo = correo,
            rol = rol.name,
            // Solo un obrero lleva capataz; los demás roles no deben arrastrar
            // una asignación vieja.
            capatazId = if (rol == Rol.OBRERO) cambios.capatazId else null,
            activo = cambios.activo,
            claveHash = cambios.clave?.takeIf { it.isNotBlank() }?.let(Claves::hash)
                ?: actual.claveHash
        )
        db.usuarioDao().guardar(actualizado)
        encolarSyncSeguro()
        return actualizado.aDominio()
    }

    override suspend fun desactivarUsuario(id: String) {
        db.usuarioDao().marcarInactivo(id)
        encolarSyncSeguro()
    }

    // SINCRONIZACIÓN

    override suspend fun sincronizarPendientes(): ResultadoSincronizacion {
        if (!servidorConfigurado()) {
            return ResultadoSincronizacion(
                enviadas = 0,
                pendientes = contarPendientes(),
                mensaje = "Servidor no configurado. Los registros siguen guardados en el teléfono.",
                exito = false,
                configurado = false
            )
        }

        var enviadas = 0
        return try {
            // La primera sincronizacion tambien asegura la semilla: asi los
            // tres perfiles locales alcanzan a viajar al backend al abrir la app.
            asegurarSemilla()
            val cliente = api()

            // Los usuarios saneados van primero. Son pocos y no llevan claves;
            // el upsert del backend es idempotente.
            val perfiles = db.usuarioDao().listar().map { it.aSaneado() }
            if (perfiles.isNotEmpty()) {
                cliente.sincronizarUsuarios(perfiles)
            }

            // Marcas en lotes de 50. Si falla un lote, se corta y queda pendiente.
            var vueltas = 0
            while (vueltas < 20) {
                val lote = db.asistenciaDao().listarPendientes(LOTE)
                if (lote.isEmpty()) break
                // Al backend llega la marca ya confirmada; si el POST falla,
                // la copia local sigue PENDIENTE porque no se marca abajo.
                val respuesta = cliente.sincronizarMarcas(
                    lote.map { it.aDominio().copy(syncState = Asistencia.SYNCED) }
                )
                db.asistenciaDao().marcarSincronizadas(lote.map { it.id })
                enviadas += respuesta.recibidas
                vueltas++
            }

            // Intentos fallidos en lotes de 50, después de usuarios y marcas.
            vueltas = 0
            while (vueltas < 20) {
                val lote = db.intentoAsistenciaDao().listarPendientes(LOTE)
                if (lote.isEmpty()) break
                val respuesta = cliente.sincronizarIntentos(
                    lote.map { it.aDominio().copy(syncState = IntentoAsistencia.SYNCED) }
                )
                db.intentoAsistenciaDao().marcarSincronizados(lote.map { it.id })
                enviadas += respuesta.recibidas
                vueltas++
            }

            vueltas = 0
            while (vueltas < 20) {
                val lote = db.solicitudDao().listarPendientes(LOTE)
                if (lote.isEmpty()) break
                val respuesta = cliente.sincronizarSolicitudes(lote.map { it.aDominio() })
                db.solicitudDao().marcarSincronizadas(lote.map { it.approvalId })
                enviadas += respuesta.recibidas
                vueltas++
            }

            // La faena se envía completa y luego se refresca desde el GET, sin
            // borrar los datos locales si el servidor no responde.
            db.faenaDao().obtenerActiva()?.let { faena ->
                val subida = cliente.subirFaena(faena.aDominio())
                val remota = runCatching { cliente.obtenerFaena(faena.siteId) }.getOrNull()
                db.faenaDao().guardar((remota ?: subida).aLocal())
            }

            val pendientes = contarPendientes()
            ResultadoSincronizacion(
                enviadas = enviadas,
                pendientes = pendientes,
                mensaje = if (pendientes == 0) {
                    "Sincronización completada."
                } else {
                    "Quedan $pendientes registros pendientes."
                },
                exito = true
            )
        } catch (cancelado: CancellationException) {
            throw cancelado
        } catch (error: Exception) {
            ResultadoSincronizacion(
                enviadas = enviadas,
                pendientes = contarPendientes(),
                mensaje = mensajeDeRed(error),
                exito = false
            )
        }
    }

    override suspend fun contarPendientes(): Int =
        db.asistenciaDao().contarPendientes() +
            db.intentoAsistenciaDao().contarPendientes() +
            db.solicitudDao().contarPendientes()

    private companion object {
        const val LOTE = 50
    }
}
