package pe.edu.unmsm.nexosalud.ui.screens.panel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeCap
import pe.edu.unmsm.nexosalud.data.repository.Comparacion
import pe.edu.unmsm.nexosalud.data.repository.Tendencia
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import pe.edu.unmsm.nexosalud.ui.theme.nexo

// Lo que muestra una tarjeta del panel: un indicador en sus dos escenarios
data class IndicadorPanel(
    val nombre: String,
    val unidad: String,
    val menosEsMejor: Boolean,
    val base: Double?,
    val piloto: Double?,
    // Tope de la barra: 100 para porcentajes; para pasos y tiempo, el mayor de los dos
    val maximo: Double = 100.0,
    val nota: String? = null,
    val enVivo: Double? = null
)

// RF15: una tarjeta por indicador, con dos barras (línea base y piloto) y la tendencia
@Composable
fun TarjetaIndicador(indicador: IndicadorPanel, modifier: Modifier = Modifier) {
    val esquema = MaterialTheme.colorScheme
    val tendencia = Comparacion.tendencia(indicador.base, indicador.piloto, indicador.menosEsMejor)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(indicador.nombre, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (indicador.menosEsMejor) "Menos es mejor" else "Más es mejor",
                        style = MaterialTheme.typography.labelMedium,
                        color = esquema.onSurfaceVariant
                    )
                }
                EtiquetaTendencia(tendencia)
            }

            Barra(
                titulo = "Línea base",
                valor = indicador.base,
                unidad = indicador.unidad,
                maximo = indicador.maximo,
                color = esquema.outline
            )
            Barra(
                titulo = "Piloto",
                valor = indicador.piloto,
                unidad = indicador.unidad,
                maximo = indicador.maximo,
                color = esquema.primary
            )

            indicador.enVivo?.let {
                Text(
                    "Ahora (sin guardar): ${Comparacion.texto(it, indicador.unidad)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = esquema.onSurfaceVariant
                )
            }
            indicador.nota?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = esquema.onSurfaceVariant)
            }
        }
    }
}

// Barra horizontal con el valor de un indicador
@Composable
private fun Barra(titulo: String, valor: Double?, unidad: String, maximo: Double, color: Color) {
    val esquema = MaterialTheme.colorScheme
    val texto = Comparacion.texto(valor, unidad)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "$titulo: $texto" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            titulo,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(72.dp)
        )
        LinearProgressIndicator(
            progress = {
                if (valor == null || maximo <= 0.0) 0f
                else (valor / maximo).coerceIn(0.0, 1.0).toFloat()
            },
            modifier = Modifier
                .weight(1f)
                .height(10.dp),
            color = color,
            trackColor = esquema.surfaceVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        Text(
            texto,
            style = MaterialTheme.typography.labelLarge,
            color = if (valor == null) esquema.onSurfaceVariant else esquema.onSurface,
            modifier = Modifier.width(84.dp)
        )
    }
}

// Etiqueta que dice si el indicador mejoró o empeoró
@Composable
private fun EtiquetaTendencia(tendencia: Tendencia) {
    val esquema = MaterialTheme.colorScheme
    val (texto, fondo, contenido) = when (tendencia) {
        Tendencia.MEJORA -> Triple("Mejora", MaterialTheme.nexo.exitoContenedor, MaterialTheme.nexo.sobreExitoContenedor)
        Tendencia.EMPEORA -> Triple("Empeora", esquema.errorContainer, esquema.onErrorContainer)
        Tendencia.IGUAL -> Triple("Igual", esquema.secondaryContainer, esquema.onSecondaryContainer)
        Tendencia.SIN_COMPARACION -> Triple("Sin comparación", esquema.surfaceVariant, esquema.onSurfaceVariant)
    }
    Etiqueta(texto = texto, fondo = fondo, contenido = contenido)
}
