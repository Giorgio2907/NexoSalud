package pe.edu.unmsm.nexosalud.ui.screens.inicio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.model.Carga
import pe.edu.unmsm.nexosalud.model.ImportacionViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso

// RF17: carga del CSV anonimizado que entrega la DIRIS Lima Norte
@Composable
fun TarjetaValidacion(viewModel: ImportacionViewModel) {
    val esquema = MaterialTheme.colorScheme
    val estado by viewModel.estado.collectAsState()
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importar)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Datos de validación (RF17)", style = MaterialTheme.typography.titleMedium)
            Text(
                "CSV separado por punto y coma. Columnas: codigo_anonimizado, cie10, " +
                    "medicamentos, alergias y resultados. Un archivo con nombres o DNI se rechaza completo.",
                style = MaterialTheme.typography.bodySmall,
                color = esquema.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { selector.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel")) },
                    enabled = estado != Carga.Cargando,
                    modifier = Modifier.height(48.dp)
                ) { Text("Cargar CSV") }
                if (estado == Carga.Cargando) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            when (val actual = estado) {
                null, Carga.Cargando -> Unit
                is Carga.Fallo -> AvisoUi(texto = actual.mensaje, tipo = TipoAviso.ERROR)
                is Carga.Listo -> {
                    val r = actual.datos
                    AvisoUi(
                        texto = "${r.leidas} filas leídas: ${r.cargadas} cargadas y ${r.rechazadas.size} rechazadas",
                        tipo = if (r.rechazadas.isEmpty()) TipoAviso.EXITO else TipoAviso.ALERTA
                    )
                    r.rechazadas.take(MAX_MOTIVOS).forEach {
                        Text(
                            "Línea ${it.linea}: ${it.motivo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = esquema.onSurfaceVariant
                        )
                    }
                    if (r.rechazadas.size > MAX_MOTIVOS) {
                        Text(
                            "y ${r.rechazadas.size - MAX_MOTIVOS} rechazadas más",
                            style = MaterialTheme.typography.bodySmall,
                            color = esquema.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private const val MAX_MOTIVOS = 30
