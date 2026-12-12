package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Las reglas de la autorización, sin Room ni pantallas: se prueban en segundos.
object ReglasAutorizacion {

    // Duraciones permitidas, en días. Es una decisión nuestra, a confirmar con el CMI.
    val DURACIONES_DIAS = listOf(7, 30, 90, 180)

    // Indica si la duración en días es una de las permitidas
    fun esDuracionValida(dias: Int): Boolean = dias in DURACIONES_DIAS

    // Calcula la fecha en que vence la autorización
    fun fechaFin(inicio: LocalDateTime, dias: Int): LocalDateTime =
        inicio.plusDays(dias.toLong())

    // Convierte una fecha al formato ISO sin nanosegundos
    fun aIso(fecha: LocalDateTime): String =
        fecha.withNano(0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    // El estado real hoy. Una autorización guardada como VIGENTE puede estar ya vencida.
    // Ante la duda se deniega: una fecha ilegible o un estado desconocido no dan acceso.
    fun estadoEfectivo(autorizacion: AutorizacionEntity, ahora: LocalDateTime): String =
        when (autorizacion.estado) {
            EstadoAutorizacion.REVOCADA -> EstadoAutorizacion.REVOCADA
            EstadoAutorizacion.VIGENTE -> {
                val fin = runCatching { LocalDateTime.parse(autorizacion.fechaFin) }.getOrNull()
                // Vence cuando la fecha actual SUPERA la fecha de fin (en la fecha de fin aún rige)
                if (fin == null || ahora.isAfter(fin)) EstadoAutorizacion.VENCIDA
                else EstadoAutorizacion.VIGENTE
            }
            else -> EstadoAutorizacion.VENCIDA
        }

    // Indica si la autorización sigue vigente en este momento
    fun estaVigente(autorizacion: AutorizacionEntity, ahora: LocalDateTime): Boolean =
        estadoEfectivo(autorizacion, ahora) == EstadoAutorizacion.VIGENTE

    // Días que le quedan a una autorización vigente, redondeados hacia arriba.
    // Es nulo si ya no rige.
    fun diasRestantes(autorizacion: AutorizacionEntity, ahora: LocalDateTime): Long? {
        if (!estaVigente(autorizacion, ahora)) return null
        val fin = LocalDateTime.parse(autorizacion.fechaFin)
        val segundos = Duration.between(ahora, fin).seconds
        return (segundos + 86_399) / 86_400
    }
}
