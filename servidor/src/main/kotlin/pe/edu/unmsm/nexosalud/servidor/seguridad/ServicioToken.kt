package pe.edu.unmsm.nexosalud.servidor.seguridad

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.JWTVerifier
import org.slf4j.LoggerFactory
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

data class TokenEmitido(val valor: String, val expiraEnEpoch: Long)

class ServicioToken(secreto: String, private val minutosVida: Long = 30) {

    init {
        require(secreto.length >= LARGO_MINIMO) {
            "El secreto del token debe tener al menos $LARGO_MINIMO caracteres"
        }
    }

    private val algoritmo = Algorithm.HMAC256(secreto)

    // Comprueba firma, emisor, audiencia y vencimiento
    val verificador: JWTVerifier = JWT.require(algoritmo)
        .withIssuer(EMISOR)
        .withAudience(AUDIENCIA)
        .build()

    // Emite un token firmado con el usuario, su rol y su establecimiento
    fun emitir(
        usuario: String,
        rol: String,
        establecimiento: String,
        ahora: Instant = Instant.now()
    ): TokenEmitido {
        val expira = ahora.plusSeconds(minutosVida * 60)
        val valor = JWT.create()
            .withIssuer(EMISOR)
            .withAudience(AUDIENCIA)
            .withJWTId(UUID.randomUUID().toString())
            .withClaim("usuario", usuario)
            .withClaim("rol", rol)
            .withClaim("establecimiento", establecimiento)
            .withIssuedAt(Date.from(ahora))
            .withExpiresAt(Date.from(expira))
            .sign(algoritmo)
        return TokenEmitido(valor, expira.epochSecond)
    }

    companion object {
        const val EMISOR = "nexo-salud"
        const val AUDIENCIA = "nexo-api"
        private const val LARGO_MINIMO = 32

        // Crea el servicio de tokens con un secreto aleatorio
        fun aleatorio(minutosVida: Long = 30): ServicioToken {
            val bytes = ByteArray(48).also { SecureRandom().nextBytes(it) }
            return ServicioToken(Base64.getEncoder().encodeToString(bytes), minutosVida)
        }

        // El secreto nunca está en el código: viene del entorno
        fun desdeEntorno(): ServicioToken {
            val minutos = System.getenv("NEXO_TOKEN_MINUTOS")?.toLongOrNull()
                ?.takeIf { it in 1..1440 } ?: 30
            val secreto = System.getenv("NEXO_JWT_SECRET")
            if (secreto != null && secreto.length >= LARGO_MINIMO) {
                return ServicioToken(secreto, minutos)
            }
            LoggerFactory.getLogger("Seguridad").warn(
                "NEXO_JWT_SECRET no está definida o es corta: se usa un secreto aleatorio. " +
                    "Los tokens dejarán de valer al reiniciar el servidor"
            )
            return aleatorio(minutos)
        }
    }
}
