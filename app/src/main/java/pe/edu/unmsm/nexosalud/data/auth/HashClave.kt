package pe.edu.unmsm.nexosalud.data.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object HashClave {

    private const val ITERACIONES = 120_000
    private const val BITS_HASH = 256
    private const val BYTES_SAL = 16
    private const val PREFIJO = "pbkdf2"
    private const val SEPARADOR = ":"

    // Hash de relleno: se verifica cuando el usuario no existe, para que
    // tarde lo mismo en fallar que un usuario que sí existe.
    val hashDeRelleno: String by lazy { crear("clave-que-nadie-usa") }

    // Genera el hash PBKDF2 de una clave con una sal aleatoria
    fun crear(clave: String): String {
        val sal = ByteArray(BYTES_SAL).also { SecureRandom().nextBytes(it) }
        val hash = derivar(clave, sal, ITERACIONES)
        return listOf(
            PREFIJO,
            ITERACIONES.toString(),
            Base64.getEncoder().encodeToString(sal),
            Base64.getEncoder().encodeToString(hash)
        ).joinToString(SEPARADOR)
    }

    // Comprueba si una clave coincide con el hash guardado
    fun verificar(clave: String, almacenado: String): Boolean {
        val partes = almacenado.split(SEPARADOR)
        if (partes.size != 4 || partes[0] != PREFIJO) return false
        val iteraciones = partes[1].toIntOrNull() ?: return false
        return try {
            val sal = Base64.getDecoder().decode(partes[2])
            val esperado = Base64.getDecoder().decode(partes[3])
            val calculado = derivar(clave, sal, iteraciones)
            MessageDigest.isEqual(esperado, calculado)
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    // Deriva el hash PBKDF2 de la clave con la sal y las iteraciones dadas
    private fun derivar(clave: String, sal: ByteArray, iteraciones: Int): ByteArray {
        val especificacion = PBEKeySpec(clave.toCharArray(), sal, iteraciones, BITS_HASH)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(especificacion).encoded
        } finally {
            especificacion.clearPassword()
        }
    }
}