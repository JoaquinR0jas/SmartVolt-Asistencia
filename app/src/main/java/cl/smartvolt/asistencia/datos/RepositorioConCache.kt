package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.local.aDominio
import cl.smartvolt.asistencia.datos.local.aLocal
import cl.smartvolt.asistencia.modelo.Asistencia
import cl.smartvolt.asistencia.modelo.Faena
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.SolicitudHoraExtra
import cl.smartvolt.asistencia.modelo.Usuario
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.HttpException

// Permite que la UI sepa si la última lectura salió de la caché local.
interface CacheObservable {
    val usandoCache: StateFlow<Boolean>
}

// Repositorio con caché: intenta el backend y guarda una copia en Room. Si la
// red falla, devuelve lo último guardado y marca usandoCache para avisar en la
// pantalla "Mostrando datos guardados".
class RepositorioConCache(
    private val remoto: Repositorio,
    private val db: AppDatabase
) : Repositorio, CacheObservable {

    private val _usandoCache = MutableStateFlow(false)
    override val usandoCache: StateFlow<Boolean> = _usandoCache.asStateFlow()

    private fun marcar(desdeCache: Boolean) {
        _usandoCache.value = desdeCache
    }

    // Ejecuta la lectura remota y actualiza la caché; ante un error lee Room.
    private suspend fun <T> leer(
        remotoFn: suspend () -> T,
        guardar: suspend (T) -> Unit,
        cacheFn: suspend () -> T
    ): T = try {
        val dato = remotoFn()
        runCatching { guardar(dato) }
        marcar(false)
        dato
    } catch (cancelado: CancellationException) {
        throw cancelado
    } catch (error: Exception) {
        // Solo la falta de red o un 5xx justifican mostrar la copia local.
        // Un 401/403 es un problema de sesión y debe llegar a la pantalla.
        val sinConexion = error is IOException ||
            (error is HttpException && error.code() in 500..599)
        if (!sinConexion) {
            marcar(false)
            throw error
        }
        marcar(true)
        cacheFn()
    }

    // Ejecuta una escritura remota y replica el resultado en la caché.
    private suspend fun <T> escribir(
        remotoFn: suspend () -> T,
        cacheFn: suspend (T) -> Unit
    ): T {
        val dato = remotoFn()
        runCatching { cacheFn(dato) }
        marcar(false)
        return dato
    }

    override suspend fun obtenerFaena(siteId: String): Faena? = leer(
        remotoFn = { remoto.obtenerFaena(siteId) },
        guardar = { faena -> faena?.let { db.faenaDao().guardar(it.aLocal()) } },
        cacheFn = { db.faenaDao().obtener(siteId)?.aDominio() }
    )

    override suspend fun guardarFaena(faena: Faena): Faena = escribir(
        remotoFn = { remoto.guardarFaena(faena) },
        cacheFn = { guardada -> db.faenaDao().guardar(guardada.aLocal()) }
    )

    override suspend fun listarAsistencias(
        siteId: String?,
        workerId: String?
    ): List<Asistencia> = leer(
        remotoFn = { remoto.listarAsistencias(siteId, workerId) },
        guardar = { marcas ->
            // La tabla se reemplaza para no dejar marcas que el servidor ya no tiene.
            db.asistenciaDao().limpiarTodo()
            marcas.forEach { db.asistenciaDao().guardar(it.aLocal()) }
        },
        cacheFn = {
            db.asistenciaDao().listar(siteId, workerId).map { it.aDominio() }
        }
    )

    override suspend fun guardarAsistencia(asistencia: Asistencia): Asistencia = escribir(
        remotoFn = { remoto.guardarAsistencia(asistencia) },
        cacheFn = { guardada -> db.asistenciaDao().guardar(guardada.aLocal()) }
    )

    override suspend fun listarSolicitudes(
        siteId: String?,
        workerId: String?
    ): List<SolicitudHoraExtra> = leer(
        remotoFn = { remoto.listarSolicitudes(siteId, workerId) },
        guardar = { solicitudes ->
            db.solicitudDao().limpiarTodo()
            solicitudes.forEach { db.solicitudDao().guardar(it.aLocal()) }
        },
        cacheFn = {
            db.solicitudDao().listar(siteId, workerId).map { it.aDominio() }
        }
    )

    override suspend fun crearSolicitud(solicitud: SolicitudHoraExtra): SolicitudHoraExtra = escribir(
        remotoFn = { remoto.crearSolicitud(solicitud) },
        cacheFn = { creada -> db.solicitudDao().guardar(creada.aLocal()) }
    )

    override suspend fun decidirSolicitud(
        approvalId: String,
        estado: String,
        approverId: String,
        nota: String?
    ): SolicitudHoraExtra = escribir(
        remotoFn = { remoto.decidirSolicitud(approvalId, estado, approverId, nota) },
        cacheFn = { actualizada -> db.solicitudDao().guardar(actualizada.aLocal()) }
    )

    override suspend fun listarUsuarios(rol: Rol?, capatazId: String?): List<Usuario> = leer(
        remotoFn = { remoto.listarUsuarios(rol, capatazId) },
        guardar = { usuarios ->
            db.usuarioDao().limpiarTodo()
            usuarios.forEach { db.usuarioDao().guardar(it.aLocal()) }
        },
        cacheFn = {
            db.usuarioDao().listar()
                .map { it.aDominio() }
                .filter { usuario ->
                    (rol == null || usuario.rol == rol) &&
                        (capatazId == null || usuario.capatazId == capatazId)
                }
        }
    )

    override suspend fun listarCuadrilla(capatazId: String): List<Usuario> = leer(
        remotoFn = { remoto.listarCuadrilla(capatazId) },
        guardar = { usuarios -> usuarios.forEach { db.usuarioDao().guardar(it.aLocal()) } },
        cacheFn = {
            db.usuarioDao().listar()
                .map { it.aDominio() }
                .filter { it.capatazId == capatazId && it.rol == Rol.OBRERO }
        }
    )

    override suspend fun crearUsuario(usuario: NuevoUsuario): Usuario = escribir(
        remotoFn = { remoto.crearUsuario(usuario) },
        cacheFn = { creado -> db.usuarioDao().guardar(creado.aLocal()) }
    )

    override suspend fun actualizarUsuario(id: String, cambios: ActualizarUsuario): Usuario = escribir(
        remotoFn = { remoto.actualizarUsuario(id, cambios) },
        cacheFn = { actualizado -> db.usuarioDao().guardar(actualizado.aLocal()) }
    )

    override suspend fun desactivarUsuario(id: String) = escribir(
        remotoFn = { remoto.desactivarUsuario(id) },
        cacheFn = { db.usuarioDao().marcarInactivo(id) }
    )

    // Borra todo lo guardado: se llama al cerrar sesión o cambiar de servidor.
    override suspend fun limpiarCache() {
        db.faenaDao().limpiarTodo()
        db.asistenciaDao().limpiarTodo()
        db.solicitudDao().limpiarTodo()
        db.usuarioDao().limpiarTodo()
    }
}
