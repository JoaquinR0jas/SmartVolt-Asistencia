package cl.smartvolt.asistencia.datos

// Contenedor simple de dependencias. Mantiene una instancia de Retrofit y de
// los repositorios para toda la app, sin necesidad de un framework de inyección.
object Contenedor {
    val apiService: ApiService by lazy { ApiCliente.crear() }
    val repositorio: Repositorio by lazy { RepositorioRemoto(apiService) }
    val auth: AuthRepository by lazy { AuthRepositoryRemoto(apiService) }
}
