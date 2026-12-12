package pe.edu.unmsm.nexosalud.ui.screens.inicio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.model.SegundoPlanoViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.worker.SegundoPlano
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Semana 15 y RF09: estado del vencimiento automático que corre con WorkManager
@Composable
fun TarjetaSegundoPlano(viewModel: SegundoPlanoViewModel) {
    val esquema = MaterialTheme.colorScheme
    val estado by viewModel.estado.collectAsState()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Vencimiento en segundo plano", style = MaterialTheme.typography.titleMedium)
            Text(
                "Cada ${SegundoPlano.INTERVALO_MINUTOS} minutos o más (según la batería), aun con la app " +
                    "cerrada, las autorizaciones que pasaron su fecha de fin quedan VENCIDAS.",
                style = MaterialTheme.typography.bodySmall,
                color = esquema.onSurfaceVariant
            )

            val texto = if (estado.activo) {
                val hora = estado.proximaRevision?.let {
                    Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                }
                if (hora != null) "Activo: próxima revisión hacia las $hora" else "Activo"
            } else {
                "Detenido: se vuelve a activar al abrir la app"
            }
            AvisoUi(texto = texto, tipo = if (estado.activo) TipoAviso.EXITO else TipoAviso.INFO)

            estado.vencidasUltimaRevision?.let { n ->
                Text(
                    when (n) {
                        0 -> "Última revisión: ninguna autorización por vencer"
                        1 -> "Última revisión: 1 autorización vencida"
                        else -> "Última revisión: $n autorizaciones vencidas"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = viewModel::revisarAhora,
                    enabled = !estado.revisando
                ) { Text(if (estado.revisando) "Revisando..." else "Revisar ahora") }
                if (estado.activo) {
                    OutlinedButton(onClick = viewModel::detener) { Text("Detener") }
                } else {
                    OutlinedButton(onClick = viewModel::activar) { Text("Activar") }
                }
            }
        }
    }
}
