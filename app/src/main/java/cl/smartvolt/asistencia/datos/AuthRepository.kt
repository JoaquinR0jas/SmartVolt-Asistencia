package cl.smartvolt.asistencia.datos

import cl.smartvolt.asistencia.modelo.DemoAccount
import cl.smartvolt.asistencia.modelo.DemoDirectory

// Contrato de autenticación. El login sigue siendo local, pero detrás de esta
// interfaz para poder reemplazarlo o mockearlo en pruebas.
interface AuthRepository {
    fun autenticar(correo: String, contrasena: String): DemoAccount?
}

// Implementación local con las cuentas de demostración.
class DemoAuthRepository : AuthRepository {
    override fun autenticar(correo: String, contrasena: String): DemoAccount? =
        DemoDirectory.authenticate(correo, contrasena)
}
