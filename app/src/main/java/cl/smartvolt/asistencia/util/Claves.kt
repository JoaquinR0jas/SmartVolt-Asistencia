package cl.smartvolt.asistencia.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Hash de contraseñas para Room. Nunca se guarda la clave escrita.
// Formato: pbkdf2$iteraciones$salBase64$hashBase64
object Claves {

    private const val ALGORITMO = "PBKDF2WithHmacSHA1"
    private const val ITERACIONES = 60_000
    private const val BITS = 256
    private const val LARGO_SAL = 16

    private val aleatorio = SecureRandom()

    fun hash(clave: String): String {
        val sal = ByteArray(LARGO_SAL).also(aleatorio::nextBytes)
        val derivada = derivar(clave, sal, ITERACIONES)
        return "pbkdf2$$ITERACIONES$${base64(sal)}$${base64(derivada)}"
    }

    // Compara en tiempo constante para no filtrar información por el tiempo.
    fun verificar(clave: String, guardado: String): Boolean {
        val partes = guardado.split('$')
        if (partes.size != 4 || partes[0] != "pbkdf2") return false
        val iteraciones = partes[1].toIntOrNull() ?: return false
        val sal = decodificar(partes[2]) ?: return false
        val esperado = decodificar(partes[3]) ?: return false
        val calculado = derivar(clave, sal, iteraciones)
        return MessageDigest.isEqual(esperado, calculado)
    }

    private fun derivar(clave: String, sal: ByteArray, iteraciones: Int): ByteArray {
        val especificacion = PBEKeySpec(clave.toCharArray(), sal, iteraciones, BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITMO)
                .generateSecret(especificacion)
                .encoded
        } finally {
            especificacion.clearPassword()
        }
    }

    private fun base64(datos: ByteArray): String = Base64.getEncoder().encodeToString(datos)

    private fun decodificar(texto: String): ByteArray? = runCatching {
        Base64.getDecoder().decode(texto)
    }.getOrNull()
}
