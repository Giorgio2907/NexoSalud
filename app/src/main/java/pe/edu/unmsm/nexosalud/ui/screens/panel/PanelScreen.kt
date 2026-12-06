package pe.edu.unmsm.nexosalud.ui.screens.panel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoEntity
import pe.edu.unmsm.nexosalud.data.repository.IndicadoresCalculados
import pe.edu.unmsm.nexosalud.model.Carga
import pe.edu.unmsm.nexosalud.model.PanelViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.fechaLegible

// RF15: compara la línea base del CMI con el piloto, indicador por indicador
@Composable
fun PanelScreen(viewModel: PanelViewModel) {
    val base by viewModel.lineaBase.collectAsState()
    val corte by viewModel.ultimoCorte.collectAsState()
    val enVivo by viewModel.enVivo.collectAsState()
    val mensaje by viewModel.mensaje.collectAsState()
    val guardando by viewModel.guardando.collectAsState()
    var mostrarDialogo by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.actualizar() }

    val vivo = (enVivo as? Carga.Listo)?.datos
    val indicadores = armarIndicadores(base, corte, vivo)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Panel comparativo", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Línea base del CMI El Progreso antes del proyecto frente al piloto de NEXO SALUD",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when (val actual = enVivo) {
                    Carga.Cargando -> Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) { CircularProgressIndicator() }
                    is Carga.Fallo -> AvisoUi(texto = actual.mensaje, tipo = TipoAviso.ERROR)
                    is Carga.Listo -> AvisoUi(
                        texto = if (corte == null)
                            "Sin cortes guardados: el piloto muestra el cálculo actual " +
                                "(${actual.datos.enviadas} referencias enviadas)"
                        else "Piloto: último corte guardado, del ${fechaLegible(corte!!.fechaRegistro)}",
                        tipo = TipoAviso.INFO
                    )
                }
            }
        }

        items(indicadores, key = { it.nombre }) { TarjetaIndicador(it) }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Fuentes", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Línea base: " + (base?.fuente ?: "sin registrar"),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Último corte del piloto: " +
                            (corte?.let { "${fechaLegible(it.fechaRegistro)} · ${it.fuente}" } ?: "ninguno"),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "\"Sin dato\" significa que no hay medición: no es cero.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                mensaje?.let {
                    AvisoUi(texto = it.texto, tipo = if (it.esError) TipoAviso.ERROR else TipoAviso.EXITO)
                }
                Button(
                    onClick = {
                        viewModel.mensajeMostrado()
                        mostrarDialogo = true
                    },
                    enabled = vivo != null && !guardando,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Guardar corte del piloto") }
                OutlinedButton(
                    onClick = viewModel::actualizar,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Recalcular") }
            }
        }
    }

    if (mostrarDialogo) {
        DialogoCorte(
            guardando = guardando,
            onGuardar = { examenes, pasos, tiempo ->
                viewModel.guardarCorte(examenes, pasos, tiempo) { mostrarDialogo = false }
            },
            onCancelar = { mostrarDialogo = false },
            error = mensaje?.takeIf { it.esError }?.texto
        )
    }
}

// D2: los tres datos que se miden a mano durante la validación, todos opcionales
@Composable
private fun DialogoCorte(
    guardando: Boolean,
    onGuardar: (String, String, String) -> Unit,
    onCancelar: () -> Unit,
    error: String?
) {
    var examenes by rememberSaveable { mutableStateOf("") }
    var pasos by rememberSaveable { mutableStateOf("") }
    var tiempo by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Guardar corte del piloto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Los indicadores calculados se guardan solos. Estos datos vienen de la " +
                        "validación; deje vacío lo que no se midió.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = examenes,
                    onValueChange = { examenes = it },
                    label = { Text("Exámenes repetidos (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pasos,
                    onValueChange = { pasos = it },
                    label = { Text("Pasos de registro") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tiempo,
                    onValueChange = { tiempo = it },
                    label = { Text("Tiempo de registro (min)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { AvisoUi(texto = it, tipo = TipoAviso.ERROR) }
            }
        },
        confirmButton = {
            Button(onClick = { onGuardar(examenes, pasos, tiempo) }, enabled = !guardando) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

// El piloto usa el último corte guardado; si no hay ninguno, el cálculo actual.
// Los datos manuales solo existen en un corte guardado (D2).
private fun armarIndicadores(
    base: MedicionProcesoEntity?,
    corte: MedicionProcesoEntity?,
    vivo: IndicadoresCalculados?
): List<IndicadorPanel> {
    val mostrarVivo = corte != null
    val pasosBase = base?.pasosRegistro?.toDouble()
    val pasosPiloto = corte?.pasosRegistro?.toDouble()
    return listOf(
        IndicadorPanel(
            nombre = "Referencias con información incompleta",
            unidad = "%",
            menosEsMejor = true,
            base = base?.pctReferenciasIncompletas,
            piloto = corte?.pctReferenciasIncompletas ?: vivo?.pctIncompletas,
            enVivo = vivo?.pctIncompletas.takeIf { mostrarVivo },
            nota = "Incompleta: el resumen no tiene al menos un medicamento, una alergia y un resultado"
        ),
        IndicadorPanel(
            nombre = "Referencias con diagnóstico no pertinente",
            unidad = "%",
            menosEsMejor = true,
            base = base?.pctNoPertinentes,
            piloto = corte?.pctNoPertinentes ?: vivo?.pctNoPertinentes,
            enVivo = vivo?.pctNoPertinentes.takeIf { mostrarVivo },
            nota = "La línea base es referencial: Cayetano Heredia, no el CMI"
        ),
        IndicadorPanel(
            nombre = "Contrarreferencias por cada 100 referencias",
            unidad = "",
            menosEsMejor = false,
            base = base?.contrarreferenciasPor100,
            piloto = corte?.contrarreferenciasPor100 ?: vivo?.contrarreferenciasPor100,
            enVivo = vivo?.contrarreferenciasPor100.takeIf { mostrarVivo }
        ),
        IndicadorPanel(
            nombre = "Accesos con autorización y registro de auditoría",
            unidad = "%",
            menosEsMejor = false,
            base = base?.pctAccesosAutorizados,
            piloto = corte?.pctAccesosAutorizados ?: vivo?.pctAccesosAutorizados,
            enVivo = vivo?.pctAccesosAutorizados.takeIf { mostrarVivo },
            nota = "Cerca del 100 % por diseño: la app no envía sin una autorización vigente"
        ),
        IndicadorPanel(
            nombre = "Exámenes repetidos por falta de información",
            unidad = "%",
            menosEsMejor = true,
            base = base?.pctExamenesRepetidos,
            piloto = corte?.pctExamenesRepetidos,
            nota = "Se registra a mano con los datos de la validación"
        ),
        IndicadorPanel(
            nombre = "Pasos de registro de la referencia",
            unidad = "pasos",
            menosEsMejor = true,
            base = pasosBase,
            piloto = pasosPiloto,
            maximo = maxOf(pasosBase ?: 0.0, pasosPiloto ?: 0.0, 1.0),
            nota = "Se registra a mano con la observación del REFCON y de la app"
        ),
        IndicadorPanel(
            nombre = "Tiempo de registro de la referencia",
            unidad = "min",
            menosEsMejor = true,
            base = base?.tiempoRegistroMin,
            piloto = corte?.tiempoRegistroMin,
            maximo = maxOf(base?.tiempoRegistroMin ?: 0.0, corte?.tiempoRegistroMin ?: 0.0, 1.0),
            nota = "Se registra a mano con la observación del REFCON y de la app"
        )
    )
}
