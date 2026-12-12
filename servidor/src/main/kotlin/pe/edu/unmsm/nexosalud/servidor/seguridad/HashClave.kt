package pe.edu.unmsm.nexosalud.servidor.seguridad

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object HashClave {

    // Valor alto a propósito: las guías actuales piden cifras de ese orden
    const val ITERACIONES = 600_000
    private const val BITS_HASH = 256
    private const val BYTES_SAL = 16
    private const val PREFIJO = "pbkdf2"
    private const val SEPARADOR = ":"

    // Se verifica cuando el usuario no existe, para tardar lo mismo que con uno real
    val hashDeRelleno: String by lazy { crear("clave-que-nadie-usa") }

    // Genera el hash PBKDF2 de una clave con una sal aleatoria
    fun crear(clave: String, iteraciones: Int = ITERACIONES): String {
        val sal = ByteArray(BYTES_SAL).also { SecureRandom().nextBytes(it) }
        val hash = derivar(clave, sal, iteraciones)
        return listOf(
            PREFIJO,
            iteraciones.toString(),
            Base64.getEncoder().encodeToString(sal),
            Base64.getEncoder().encodeToString(hash)
        ).joinToString(SEPARADOR)
    }

    // Comprueba si una clave coincide con el hash guardado
    fun verificar(clave: String, almacenado: String): Boolean {
        val partes = almacenado.split(SEPARADOR)
        if (partes.size != 4 || partes[0] != PREFIJO) return false
        val iteraciones = partes[1].toIntOrNull()?.takeIf { it > 0 } ?: return false
        return try {
            val sal = Base64.getDecoder().decode(partes[2])
            val esperado = Base64.getDecoder().decode(partes[3])
            MessageDigest.isEqual(esperado, derivar(clave, sal, iteraciones))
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
