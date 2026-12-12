package pe.edu.unmsm.nexosalud.ui.screens.referencia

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import pe.edu.unmsm.nexosalud.data.local.Especialidades
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.repository.Pertinencia
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.model.ReferenciaViewModel
import pe.edu.unmsm.nexosalud.model.ResumenViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.fechaLegible
import java.text.Normalizer

// Pantalla para registrar una referencia del paciente
@Composable
fun NuevaReferenciaScreen(
    idPaciente: Int,
    referenciaViewModel: ReferenciaViewModel,
    resumenViewModel: ResumenViewModel,
    pacienteViewModel: PacienteViewModel,
    onGuardado: () -> Unit,
    onCancelar: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme
    val sesion by referenciaViewModel.sesion.collectAsState()
    val hospitales by referenciaViewModel.hospitales.collectAsState()
    val borrador by referenciaViewModel.borrador.collectAsState()
    val mensaje by referenciaViewModel.mensaje.collectAsState()
    val guardando by referenciaViewModel.guardando.collectAsState()

    val flujoPaciente = remember(idPaciente) { pacienteViewModel.listarPorId(idPaciente) }
    val paciente by flujoPaciente.collectAsState(initial = emptyList())

    val flujoResumenes = remember(idPaciente) { resumenViewModel.resumenesDe(idPaciente) }
    val resumenes by flujoResumenes.collectAsState(initial = null)
    val ultimo = resumenes?.firstOrNull()

    var consulta by rememberSaveable { mutableStateOf("") }
    var mostrarDialogo by rememberSaveable { mutableStateOf(false) }

    // Si hay un solo hospital, queda elegido por defecto
    val destino = borrador.idDestino ?: hospitales.singleOrNull()?.id

    val sugerencias = remember(consulta) {
        val q = sinTildes(consulta.trim())
        Especialidades.lista
            .filter { q.isEmpty() || sinTildes(it).contains(q, ignoreCase = true) }
            .take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Nueva referencia", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Paciente: ${paciente.firstOrNull()?.codigoAnonimo ?: "..."}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = esquema.onSurfaceVariant
                )
            }
        }

        // ----- Origen (automático) -----
        item {
            TarjetaSeccion {
                Text("Origen", style = MaterialTheme.typography.titleMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = sesion?.nombreEstablecimiento.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Etiqueta(
                        texto = "Automático",
                        fondo = esquema.secondaryContainer,
                        contenido = esquema.onSecondaryContainer
                    )
                }
            }
        }

        // ----- Destino -----
        item {
            TarjetaSeccion {
                Text("Destino", style = MaterialTheme.typography.titleMedium)
                if (hospitales.isEmpty()) {
                    Text(
                        "No hay hospitales registrados",
                        style = MaterialTheme.typography.bodyMedium,
                        color = esquema.onSurfaceVariant
                    )
                }
                hospitales.forEach { hospital ->
                    FilterChip(
                        selected = destino == hospital.id,
                        onClick = { referenciaViewModel.elegirDestino(hospital.id) },
                        label = { Text(hospital.nombre) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // ----- Especialidad solicitada -----
        item {
            TarjetaSeccion {
                Text("Especialidad solicitada", style = MaterialTheme.typography.titleMedium)
                val elegida = borrador.especialidad
                if (elegida != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            elegida,
                            style = MaterialTheme.typography.bodyLarge,
                            color = esquema.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            referenciaViewModel.quitarEspecialidad()
                            consulta = ""
                        }) { Text("Cambiar") }
                    }
                } else {
                    OutlinedTextField(
                        value = consulta,
                        onValueChange = { consulta = it },
                        label = { Text("Buscar especialidad") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (sugerencias.isEmpty()) {
                        Text(
                            "Sin coincidencias",
                            style = MaterialTheme.typography.bodySmall,
                            color = esquema.onSurfaceVariant
                        )
                    }
                    sugerencias.forEach { especialidad ->
                        Text(
                            text = especialidad,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    referenciaViewModel.elegirEspecialidad(especialidad)
                                    consulta = ""
                                }
                                .padding(vertical = 10.dp)
                        )
                        HorizontalDivider()
                    }
                }
            }
        }

        // ----- Resumen que se enviará -----
        item {
            TarjetaSeccion {
                Text("Resumen clínico", style = MaterialTheme.typography.titleMedium)
                when {
                    resumenes == null -> Text(
                        "Cargando...",
                        color = esquema.onSurfaceVariant
                    )

                    ultimo == null -> AvisoUi(
                        texto = "Registre primero un resumen clínico para este paciente",
                        tipo = TipoAviso.ERROR
                    )

                    else -> {
                        val principal = ultimo.datos.items
                            .firstOrNull { it.tipo == TipoItem.DIAGNOSTICO }
                        Text(
                            "Se enviará el resumen más reciente, generado el " +
                                    fechaLegible(ultimo.datos.resumen.fechaGeneracion),
                            style = MaterialTheme.typography.bodySmall,
                            color = esquema.onSurfaceVariant
                        )
                        if (principal != null) {
                            Text(
                                principal.codigoCie10.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                color = esquema.primary
                            )
                            Text(principal.descripcion, style = MaterialTheme.typography.bodyMedium)
                        }
                        ultimo.diagnosticoNoPertinente?.let {
                            AvisoUi(texto = Pertinencia.mensaje(it), tipo = TipoAviso.ALERTA)
                        }
                    }
                }
            }
        }

        // ----- Registrar -----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                mensaje?.takeIf { it.esError }?.let {
                    AvisoUi(texto = it.texto, tipo = TipoAviso.ERROR)
                }
                if (destino == null || borrador.especialidad == null) {
                    Text(
                        "Seleccione el destino y la especialidad para continuar",
                        style = MaterialTheme.typography.bodySmall,
                        color = esquema.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        if (ultimo?.tieneAlerta == true) {
                            mostrarDialogo = true
                        } else {
                            referenciaViewModel.guardar(idPaciente, false, onGuardado)
                        }
                    },
                    enabled = destino != null && borrador.especialidad != null &&
                            ultimo != null && !guardando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text(if (guardando) "Guardando..." else "Registrar referencia") }
                OutlinedButton(
                    onClick = onCancelar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text("Cancelar") }
            }
        }
    }

    // ----- ¿Mantener la referencia? (diagrama de actividades) -----
    val alerta = ultimo?.diagnosticoNoPertinente
    if (mostrarDialogo && alerta != null) {
        AlertDialog(
            onDismissRequest = { mostrarDialogo = false },
            title = { Text("¿Mantener la referencia?") },
            text = {
                Text(
                    Pertinencia.mensaje(alerta) +
                            ". ¿Desea mantener la referencia de todos modos?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    mostrarDialogo = false
                    referenciaViewModel.guardar(idPaciente, true, onGuardado)
                }) { Text("Mantener la referencia") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogo = false }) { Text("Cancelar") }
            }
        )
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

// Permite buscar "cardiologia" y encontrar "Cardiología"
private fun sinTildes(texto: String): String =
    Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")