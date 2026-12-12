package pe.edu.unmsm.nexosalud.servidor.modelo

import java.time.LocalDateTime
import java.time.ZoneId

// La regla de vigencia, igual que en la app. Ante la duda, se deniega.
object ReglasAutorizacion {
    const val VIGENTE = "VIGENTE"
    const val REVOCADA = "REVOCADA"
    const val VENCIDA = "VENCIDA"

    // Las fechas de la autorización no llevan zona: se comparan con la hora de Lima
    private val ZONA = ZoneId.of("America/Lima")

    // Fecha y hora actual en la zona horaria de Lima
    fun ahora(): LocalDateTime = LocalDateTime.now(ZONA).withNano(0)

    // Estado real de una autorización hoy (una vigente puede estar ya vencida)
    fun estadoEfectivo(estado: String, fechaFin: String, ahora: LocalDateTime): String =
        when (estado) {
            REVOCADA -> REVOCADA
            VIGENTE -> {
                val fin = runCatching { LocalDateTime.parse(fechaFin) }.getOrNull()
                if (fin == null || ahora.isAfter(fin)) VENCIDA else VIGENTE
            }
            else -> VENCIDA
        }
}
