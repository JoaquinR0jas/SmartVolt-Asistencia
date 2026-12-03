package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Usuario

// Respuesta de POST /api/auth/login: el token de sesión y el usuario autenticado.
data class LoginResponse(
    val token: String,
    val usuario: Usuario
)

// Contrato de autenticación contra el backend.
interface AuthRepository {
    suspend fun login(correo: String, clave: String): LoginResponse

    suspend fun logout()
}

// Implementación remota del login y del cierre de sesión.
class AuthRepositoryRemoto(
    private val api: ApiService
) : AuthRepository {

    override suspend fun login(correo: String, clave: String): LoginResponse =
        api.login(LoginRequest(correo = correo.trim(), clave = clave))

    override suspend fun logout() {
        api.logout()
    }
}
