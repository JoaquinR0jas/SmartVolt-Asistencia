package cl.smartvolt.asistencia.datos.sesion

import android.content.Context
import android.content.SharedPreferences
import cl.smartvolt.asistencia.modelo.Rol
import cl.smartvolt.asistencia.modelo.Usuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Sesión local persistida en SharedPreferences. No hay token ni validación
// remota: al abrir la app se recupera el usuario guardado en este teléfono.
object Sesion {

    private const val PREFERENCIAS = "smartvolt_sesion"
    private const val CLAVE_ID = "usuario_id"
    private const val CLAVE_NOMBRE = "usuario_nombre"
    private const val CLAVE_CORREO = "usuario_correo"
    private const val CLAVE_ROL = "usuario_rol"
    private const val CLAVE_FAENA = "usuario_faena"
    private const val CLAVE_CAPATAZ = "usuario_capataz"
    private const val CLAVE_ACTIVO = "usuario_activo"

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    var usuario: Usuario? = null
        private set

    // La pantalla observa este flujo para enterarse de que el perfil cambió.
    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual.asStateFlow()

    // Se llama al abrir la app: restaura la sesión guardada, si existe.
    fun iniciar(context: Context) {
        prefs = context.applicationContext
            .getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
        val guardado = leer()
        usuario = guardado
        _usuarioActual.value = guardado
    }

    // Inicia y persiste la sesión tras un login local.
    fun iniciar(usuario: Usuario) {
        this.usuario = usuario
        _usuarioActual.value = usuario
        guardar(usuario)
    }

    // Refresca el usuario guardado después de editar el perfil.
    fun actualizarUsuario(usuario: Usuario) {
        this.usuario = usuario
        _usuarioActual.value = usuario
        guardar(usuario)
    }

    fun cerrar() {
        usuario = null
        _usuarioActual.value = null
        prefs?.edit()?.clear()?.apply()
    }

    fun actual(): Usuario? = usuario

    private fun guardar(usuario: Usuario) {
        prefs?.edit()
            ?.putString(CLAVE_ID, usuario.id)
            ?.putString(CLAVE_NOMBRE, usuario.nombre)
            ?.putString(CLAVE_CORREO, usuario.correo)
            ?.putString(CLAVE_ROL, usuario.rol.name)
            ?.putString(CLAVE_FAENA, usuario.faenaId)
            ?.putString(CLAVE_CAPATAZ, usuario.capatazId)
            ?.putBoolean(CLAVE_ACTIVO, usuario.activo)
            ?.apply()
    }

    private fun leer(): Usuario? {
        val almacen = prefs ?: return null
        val id = almacen.getString(CLAVE_ID, null) ?: return null
        return Usuario(
            id = id,
            nombre = almacen.getString(CLAVE_NOMBRE, "").orEmpty(),
            correo = almacen.getString(CLAVE_CORREO, "").orEmpty(),
            rol = runCatching {
                Rol.valueOf(almacen.getString(CLAVE_ROL, Rol.OBRERO.name).orEmpty())
            }.getOrDefault(Rol.OBRERO),
            faenaId = almacen.getString(CLAVE_FAENA, "").orEmpty(),
            capatazId = almacen.getString(CLAVE_CAPATAZ, null),
            activo = almacen.getBoolean(CLAVE_ACTIVO, true)
        )
    }
}
