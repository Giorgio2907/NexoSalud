package pe.edu.unmsm.nexosalud.servidor.seguridad

import java.time.Duration
import java.time.Instant

// Frena la fuerza bruta: tras varios fallos seguidos, el usuario queda bloqueado un rato
class LimitadorIntentos(
    private val maxFallos: Int = 5,
    private val ventanaSegundos: Long = 300,
    private val bloqueoSegundos: Long = 300,
    private val reloj: () -> Instant = { Instant.now() }
) {
    private class Estado(val desde: Instant) {
        var fallos = 0
        var bloqueadoHasta: Instant? = null
    }

    private val estados = HashMap<String, Estado>()

    // Segundos que le faltan al bloqueo; 0 si puede intentar
    @Synchronized
    fun segundosBloqueado(clave: String): Long {
        val hasta = estados[clave]?.bloqueadoHasta ?: return 0
        val restante = Duration.between(reloj(), hasta).seconds
        if (restante <= 0) {
            estados.remove(clave)
            return 0
        }
        return restante
    }

    // Suma un intento fallido de login y bloquea si se pasa del límite
    @Synchronized
    fun registrarFallo(clave: String) {
        val ahora = reloj()
        val vigente = estados[clave]
            ?.takeIf { Duration.between(it.desde, ahora).seconds <= ventanaSegundos }
        val estado = vigente ?: Estado(ahora).also { estados[clave] = it }
        estado.fallos++
        if (estado.fallos >= maxFallos) {
            estado.bloqueadoHasta = ahora.plusSeconds(bloqueoSegundos)
        }
    }

    // Borra los intentos fallidos después de un login correcto
    @Synchronized
    fun registrarExito(clave: String) {
        estados.remove(clave)
    }
}
