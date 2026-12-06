package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.Usuario

// Respuesta de POST /api/auth/login y /api/auth/registro: token y usuario.
data class LoginResponse(
    val token: String,
    val usuario: Usuario
)

// Contrato de autenticación contra el backend. Incluye registro público,
// recuperación de clave y actualización del perfil.
interface AuthRepository {
    // El correo se recorta (trim) en la implementación para evitar espacios.
    suspend fun login(correo: String, clave: String): LoginResponse

    suspend fun registrar(nombre: String, correo: String, clave: String): LoginResponse

    suspend fun recuperar(correo: String): RecuperarResponse

    // La clave es opcional: si viene null o vacía, se conserva la actual.
    suspend fun actualizarPerfil(nombre: String, correo: String, clave: String?): Usuario

    suspend fun logout()
}

// Implementación remota del login, registro, recuperación y perfil.
class AuthRepositoryRemoto(
    private val api: ApiService
) : AuthRepository {

    override suspend fun login(correo: String, clave: String): LoginResponse =
        api.login(LoginRequest(correo = correo.trim(), clave = clave))

    override suspend fun registrar(nombre: String, correo: String, clave: String): LoginResponse =
        api.registrar(
            RegistroRequest(
                nombre = nombre.trim(),
                correo = correo.trim(),
                clave = clave
            )
        )

    override suspend fun recuperar(correo: String): RecuperarResponse =
        api.recuperar(RecuperarRequest(correo = correo.trim()))

    // Al backend solo le mandamos la clave si el usuario escribió una nueva.
    override suspend fun actualizarPerfil(
        nombre: String,
        correo: String,
        clave: String?
    ): Usuario = api.actualizarPerfil(
        PerfilRequest(
            nombre = nombre.trim(),
            correo = correo.trim(),
            clave = clave?.takeIf { it.isNotBlank() }
        )
    )

    override suspend fun logout() {
        api.logout()
    }
}
