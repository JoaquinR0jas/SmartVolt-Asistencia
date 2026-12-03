package cl.smartvolt.asistencia.datos

import android.content.Context
import cl.smartvolt.asistencia.datos.local.AppDatabase
import cl.smartvolt.asistencia.util.Servidor

// Contenedor simple de dependencias. Mantiene una instancia de Retrofit, de la
// base local y de los repositorios para toda la app, sin framework de inyección.
object Contenedor {

    @Volatile
    private var contexto: Context? = null

    // Se llama al abrir la app. Prepara la URL configurable y la base Room.
    fun iniciar(context: Context) {
        this.contexto = context.applicationContext
        Servidor.iniciar(context)
    }

    val apiService: ApiService by lazy { ApiCliente.crear() }

    // Repositorio con caché Room cuando hay contexto; sin contexto (pruebas
    // unitarias aisladas) queda el repositorio remoto puro.
    val repositorio: Repositorio by lazy {
        val app = contexto
        if (app == null) {
            RepositorioRemoto(apiService)
        } else {
            RepositorioConCache(
                remoto = RepositorioRemoto(apiService),
                db = AppDatabase.crear(app)
            )
        }
    }

    val auth: AuthRepository by lazy { AuthRepositoryRemoto(apiService) }

    val clima: ClimaRepositorio by lazy {
        ClimaRepositorioRemoto(ClimaApiCliente.crear())
    }
}
