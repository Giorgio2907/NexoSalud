package pe.edu.unmsm.nexosalud.servidor.seguridad

import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

// Tokens cerrados antes de vencer. Se olvidan cuando vence su fecha natural.
class ListaNegraTokens {
    private val revocados = ConcurrentHashMap<String, Long>()

    // Marca un token como revocado hasta que expire
    fun revocar(idToken: String, expiraEnEpoch: Long) {
        purgar()
        revocados[idToken] = expiraEnEpoch
    }

    // Indica si un token fue revocado (cierre de sesión)
    fun estaRevocado(idToken: String): Boolean = revocados.containsKey(idToken)

    // Quita de la lista los tokens que ya expiraron
    private fun purgar() {
        val ahora = Instant.now().epochSecond
        revocados.entries.removeIf { it.value < ahora }
    }
}
