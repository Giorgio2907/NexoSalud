package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.local.TipoItem
import kotlin.math.round

// Lo mínimo que necesitan las fórmulas, sin depender de Room
data class ReferenciaMedida(
    val id: Int,
    val enviada: Boolean,
    val tiposEnResumen: Set<String>,
    val tieneContrarreferencia: Boolean,
    val envioAuditado: Boolean
)

data class IndicadoresCalculados(
    val enviadas: Int,
    val pctIncompletas: Double?,
    val pctNoPertinentes: Double?,
    val contrarreferenciasPor100: Double?,
    val pctAccesosAutorizados: Double?
)

// RF15: las reglas de los indicadores del piloto, sin Room ni pantallas
object Indicadores {

    private val TIPOS_COMPLETOS = setOf(TipoItem.MEDICAMENTO, TipoItem.ALERGIA, TipoItem.RESULTADO)

    // El 4.2 escribe "Referencia N a <hospital>" en el detalle del envío permitido
    private val REFERENCIA_EN_DETALLE = Regex("^Referencia (\\d+)\\b")

    // D1: completa = tiene al menos un medicamento, una alergia y un resultado
    fun esCompleta(tipos: Set<String>): Boolean = tipos.containsAll(TIPOS_COMPLETOS)

    // Calcula los indicadores del panel a partir de las referencias
    fun calcular(
        referencias: List<ReferenciaMedida>,
        registradas: Int,
        decisionesPertinencia: Int
    ): IndicadoresCalculados {
        // Solo cuentan las enviadas: una REGISTRADA todavía no salió del CMI
        val enviadas = referencias.filter { it.enviada }
        return IndicadoresCalculados(
            enviadas = enviadas.size,
            pctIncompletas = porcentaje(enviadas.count { !esCompleta(it.tiposEnResumen) }, enviadas.size),
            pctNoPertinentes = porcentaje(decisionesPertinencia, registradas),
            contrarreferenciasPor100 = porcentaje(enviadas.count { it.tieneContrarreferencia }, enviadas.size),
            pctAccesosAutorizados = porcentaje(enviadas.count { it.envioAuditado }, enviadas.size)
        )
    }

    // Nulo si no hay base: no se divide entre cero. Redondeado a 2 decimales.
    fun porcentaje(parte: Int, total: Int): Double? =
        if (total <= 0) null else round(parte * 10_000.0 / total) / 100.0

    // El id de la referencia que figura en el detalle de la auditoría, o nulo
    fun idReferenciaDelDetalle(detalle: String?): Int? =
        detalle?.let { REFERENCIA_EN_DETALLE.find(it)?.groupValues?.get(1)?.toIntOrNull() }
}
