package cl.smartvolt.asistencia.datos

import android.content.Context
import cl.smartvolt.asistencia.datos.api.ApiCliente
import cl.smartvolt.asistencia.datos.api.ApiService
import cl.smartvolt.asistencia.datos.api.ClimaApiCliente
import cl.smartvolt.asistencia.datos.api.ClimaRepositorio
import cl.smartvolt.asistencia.datos.api.ClimaRepositorioRemoto
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.datos.local.SemillaLocal
import cl.smartvolt.asistencia.datos.repositorio.Repositorio
import cl.smartvolt.asistencia.datos.repositorio.RepositorioOffline
import cl.smartvolt.asistencia.sync.ProgramadorSync
import cl.smartvolt.asistencia.util.Servidor
import cl.smartvolt.asistencia.datos.sesion.Sesion

// Contenedor simple de dependencias. Mantiene una instancia de Retrofit, de la
// base local y del repositorio para toda la app, sin framework de inyección.
object Contenedor {

    @Volatile
    private var contexto: Context? = null

    // Se llama al abrir la app. Prepara la URL de sincronización, la sesión y Room.
    fun iniciar(context: Context) {
        this.contexto = context.applicationContext
        Servidor.iniciar(context)
        Sesion.iniciar(context)
    }

    val apiService: ApiService by lazy { ApiCliente.crear() }

    val baseDatos: AppDatabase by lazy {
        val app = contexto ?: error("Contenedor.iniciar() debe llamarse antes de usar la base")
        AppDatabase.crear(app)
    }

    // Repositorio local: no hay variante remota ni caché alternativa.
    val repositorio: Repositorio by lazy {
        val app = contexto ?: error("Contenedor.iniciar() debe llamarse antes de usar el repositorio")
        RepositorioOffline(
            db = baseDatos,
            api = { apiService },
            encolarSync = { ProgramadorSync.encolar(app) },
            asegurarSemilla = { SemillaLocal.asegurar(app, baseDatos) },
            servidorConfigurado = { Servidor.configurado() }
        )
    }

    val clima: ClimaRepositorio by lazy {
        ClimaRepositorioRemoto(ClimaApiCliente.crear())
    }
}
