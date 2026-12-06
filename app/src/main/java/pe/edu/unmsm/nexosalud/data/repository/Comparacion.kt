package pe.edu.unmsm.nexosalud.data.repository

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

enum class Tendencia { MEJORA, EMPEORA, IGUAL, SIN_COMPARACION }

// RF15: cómo se compara la línea base con el piloto, sin pantallas
object Comparacion {

    // menosEsMejor: incompletas, no pertinentes, exámenes repetidos, pasos, tiempo
    fun tendencia(base: Double?, piloto: Double?, menosEsMejor: Boolean): Tendencia = when {
        base == null || piloto == null -> Tendencia.SIN_COMPARACION
        piloto == base -> Tendencia.IGUAL
        (piloto < base) == menosEsMejor -> Tendencia.MEJORA
        else -> Tendencia.EMPEORA
    }

    // Como en el informe: coma decimal y hasta dos decimales. Nulo es "Sin dato", nunca 0.
    fun texto(valor: Double?, unidad: String): String {
        if (valor == null) return "Sin dato"
        val simbolos = DecimalFormatSymbols().apply {
            decimalSeparator = ','
            groupingSeparator = ' '
        }
        val numero = DecimalFormat("#,##0.##", simbolos).format(valor)
        return if (unidad.isEmpty()) numero else "$numero $unidad"
    }
}
