package pe.edu.unmsm.nexosalud.ui.screens.resumen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.nombreTipoItem
import pe.edu.unmsm.nexosalud.data.repository.Pertinencia
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.model.ResumenViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaTipoItem
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso

// Pantalla para registrar un resumen clínico del paciente
@Composable
fun NuevoResumenScreen(
    idPaciente: Int,
    resumenViewModel: ResumenViewModel,
    pacienteViewModel: PacienteViewModel,
    onGuardado: () -> Unit,
    onCancelar: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme
    val borrador by resumenViewModel.borrador.collectAsState()
    val diagnosticos by resumenViewModel.diagnosticos.collectAsState()
    val mensaje by resumenViewModel.mensaje.collectAsState()
    val guardando by resumenViewModel.guardando.collectAsState()

    val flujoPaciente = remember(idPaciente) { pacienteViewModel.listarPorId(idPaciente) }
    val paciente by flujoPaciente.collectAsState(initial = emptyList())

    var consulta by rememberSaveable { mutableStateOf("") }
    var tipoNuevo by rememberSaveable { mutableStateOf(TipoItem.MEDICAMENTO) }
    var textoNuevo by rememberSaveable { mutableStateOf("") }

    val sugerencias = remember(diagnosticos, consulta) {
        val q = consulta.trim()
        if (q.length < 2) emptyList()
        else diagnosticos.filter {
            it.codigo.contains(q, ignoreCase = true) ||
                    it.descripcion.contains(q, ignoreCase = true)
        }.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Nuevo resumen clínico", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Paciente: ${paciente.firstOrNull()?.codigoAnonimo ?: "..."}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = esquema.onSurfaceVariant
                )
            }
        }

        // ----- Diagnóstico principal (obligatorio) -----
        item {
            TarjetaSeccion {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Diagnóstico principal", style = MaterialTheme.typography.titleMedium)
                    Etiqueta(
                        texto = "Obligatorio",
                        fondo = esquema.secondaryContainer,
                        contenido = esquema.onSecondaryContainer
                    )
                }

                val elegido = borrador.diagnostico
                if (elegido != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                elegido.codigo,
                                style = MaterialTheme.typography.titleMedium,
                                color = esquema.primary
                            )
                            Text(elegido.descripcion, style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = {
                            resumenViewModel.quitarDiagnostico()
                            consulta = ""
                        }) { Text("Cambiar") }
                    }
                    if (elegido.noPertinente) {
                        AvisoUi(
                            texto = Pertinencia.mensaje(elegido) +
                                    ". Puede guardar el resumen, pero revise si corresponde referir al paciente",
                            tipo = TipoAviso.ALERTA
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = consulta,
                        onValueChange = { consulta = it },
                        label = { Text("Buscar código o nombre") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (consulta.trim().length < 2) {
                        Text(
                            "Escriba el código o el nombre del diagnóstico",
                            style = MaterialTheme.typography.bodySmall,
                            color = esquema.onSurfaceVariant
                        )
                    } else if (sugerencias.isEmpty()) {
                        Text(
                            "Sin coincidencias en el catálogo",
                            style = MaterialTheme.typography.bodySmall,
                            color = esquema.onSurfaceVariant
                        )
                    } else {
                        sugerencias.forEach { d ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        resumenViewModel.seleccionarDiagnostico(d)
                                        consulta = ""
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        d.codigo,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = esquema.primary
                                    )
                                    if (d.noPertinente) {
                                        Etiqueta(
                                            texto = "No pertinente",
                                            fondo = esquema.tertiaryContainer,
                                            contenido = esquema.onTertiaryContainer
                                        )
                                    }
                                }
                                Text(d.descripcion, style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        // ----- Otros datos clínicos (opcionales) -----
        item {
            TarjetaSeccion {
                Text("Otros datos clínicos", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Opcional: medicamentos, alergias y resultados relevantes",
                    style = MaterialTheme.typography.bodySmall,
                    color = esquema.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TipoItem.MEDICAMENTO, TipoItem.ALERGIA, TipoItem.RESULTADO)
                        .forEach { tipo ->
                            FilterChip(
                                selected = tipoNuevo == tipo,
                                onClick = { tipoNuevo = tipo },
                                label = { Text(nombreTipoItem(tipo)) }
                            )
                        }
                }

                OutlinedTextField(
                    value = textoNuevo,
                    onValueChange = { textoNuevo = it.take(200).replace("\n", " ") },
                    label = { Text("Descripción") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        resumenViewModel.agregarItem(tipoNuevo, textoNuevo)
                        textoNuevo = ""
                    },
                    enabled = textoNuevo.trim().length >= 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text("Agregar dato") }

                borrador.items.forEachIndexed { posicion, item ->
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EtiquetaTipoItem(item.tipo)
                        Text(
                            item.descripcion,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { resumenViewModel.quitarItem(posicion) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Quitar dato")
                        }
                    }
                }
            }
        }

        // ----- Guardar -----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                mensaje?.takeIf { it.esError }?.let {
                    AvisoUi(texto = it.texto, tipo = TipoAviso.ERROR)
                }
                if (borrador.diagnostico == null) {
                    Text(
                        "Seleccione el diagnóstico CIE-10 para poder guardar",
                        style = MaterialTheme.typography.bodySmall,
                        color = esquema.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { resumenViewModel.guardar(idPaciente, onGuardado) },
                    enabled = borrador.diagnostico != null && !guardando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text(if (guardando) "Guardando..." else "Guardar resumen") }
                OutlinedButton(
                    onClick = onCancelar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text("Cancelar") }
            }
        }
    }
}

// Tarjeta que agrupa una sección del formulario
@Composable
private fun TarjetaSeccion(contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = contenido
        )
    }
}