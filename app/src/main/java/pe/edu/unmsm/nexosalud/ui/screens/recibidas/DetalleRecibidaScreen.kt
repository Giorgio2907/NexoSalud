package pe.edu.unmsm.nexosalud.ui.screens.recibidas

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaResponse
import pe.edu.unmsm.nexosalud.model.EstadoContrarreferencia
import pe.edu.unmsm.nexosalud.data.repository.DetalleRecibido
import pe.edu.unmsm.nexosalud.model.Carga
import pe.edu.unmsm.nexosalud.model.RecibidasViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaEstadoReferencia
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaTipoItem
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.fechaLegible

// Pantalla con el detalle de una referencia recibida y su contrarreferencia
@Composable
fun DetalleRecibidaScreen(
    idServidor: Int,
    viewModel: RecibidasViewModel,
    onVolver: () -> Unit
) {
    val estado by viewModel.detalle.collectAsState()
    val contra by viewModel.contrarreferencia.collectAsState()

    LaunchedEffect(idServidor) {
        viewModel.reiniciarContrarreferencia()
        viewModel.abrir(idServidor)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (val actual = estado) {
            Carga.Cargando -> item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
            }

            is Carga.Fallo -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (actual.denegado) {
                        Text(
                            "Acceso denegado",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (actual.sesionVencida) {
                        Text(
                            "Sesión vencida",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    AvisoUi(texto = actual.mensaje, tipo = TipoAviso.ERROR)
                    // Ni una denegación ni una sesión vencida se arreglan reintentando
                    if (!actual.denegado && !actual.sesionVencida) {
                        OutlinedButton(
                            onClick = { viewModel.abrir(idServidor) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Reintentar") }
                    }
                }
            }

            is Carga.Listo -> {
                val datos = actual.datos
                item { Cabecera(datos) }
                item {
                    AvisoUi(
                        texto = "Resumen recibido: no necesita volver a registrarlo",
                        tipo = TipoAviso.INFO
                    )
                }
                item { ResumenClinico(datos) }
                item {
                    SeccionContrarreferencia(
                        referencia = datos.referencia,
                        estado = contra,
                        onCambiar = viewModel::cambiarIndicaciones,
                        onEnviar = { viewModel.enviarContrarreferencia(idServidor) }
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onVolver,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) { Text("Volver a la lista") }
        }
    }
}

// Cabecera con los datos de la referencia recibida
@Composable
private fun Cabecera(datos: DetalleRecibido) {
    val esquema = MaterialTheme.colorScheme
    val referencia = datos.referencia
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Código anonimizado",
                        style = MaterialTheme.typography.labelMedium,
                        color = esquema.onSurfaceVariant
                    )
                    Text(referencia.codigoPaciente, style = MaterialTheme.typography.titleLarge)
                }
                EtiquetaEstadoReferencia(referencia.estado)
            }
            Text(
                "Especialidad solicitada: ${referencia.especialidad}",
                style = MaterialTheme.typography.bodyLarge
            )
            Text("Origen: ${referencia.origen}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Referencia: ${fechaLegible(referencia.fecha)}",
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
            Text(
                "Recibida: ${fechaLegible(referencia.fechaRecepcion)}",
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
        }
    }
}

// Tarjeta con el resumen clínico que llegó en el paquete
@Composable
private fun ResumenClinico(datos: DetalleRecibido) {
    val esquema = MaterialTheme.colorScheme
    val resumen = datos.resumen
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Resumen clínico", style = MaterialTheme.typography.titleMedium)
            Text(
                "Generado por ${resumen.establecimiento} el ${resumen.fecha}",
                style = MaterialTheme.typography.bodySmall,
                color = esquema.onSurfaceVariant
            )
            HorizontalDivider()
            resumen.diagnosticos.forEach { diagnostico ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EtiquetaTipoItem(TipoItem.DIAGNOSTICO)
                    Column(modifier = Modifier.weight(1f)) {
                        diagnostico.codigo?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.titleMedium,
                                color = esquema.primary
                            )
                        }
                        Text(diagnostico.texto, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            resumen.alergias.forEach { Fila(TipoItem.ALERGIA, it) }
            resumen.medicamentos.forEach { Fila(TipoItem.MEDICAMENTO, it) }
            resumen.resultados.forEach { Fila(TipoItem.RESULTADO, it) }
        }
    }
}

// Fila con la etiqueta del tipo y el texto de un ítem
@Composable
private fun Fila(tipo: String, texto: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EtiquetaTipoItem(tipo)
        Text(texto, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

// RF13: el hospital registra lo que devuelve al CMI; una vez enviada, solo se muestra
@Composable
private fun SeccionContrarreferencia(
    referencia: ReferenciaResponse,
    estado: EstadoContrarreferencia,
    onCambiar: (String) -> Unit,
    onEnviar: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme
    val enviada = referencia.contrarreferenciaIndicaciones
    if (enviada == null && referencia.estado != EstadoReferencia.RECIBIDA) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Contrarreferencia", style = MaterialTheme.typography.titleMedium)
            estado.exito?.let { AvisoUi(texto = it, tipo = TipoAviso.EXITO) }
            if (enviada != null) {
                Text(enviada, style = MaterialTheme.typography.bodyMedium)
                referencia.contrarreferenciaFecha?.let {
                    Text(
                        "Enviada: ${fechaLegible(it)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = esquema.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    "Indique al CMI el resultado de la atención y las indicaciones de seguimiento",
                    style = MaterialTheme.typography.bodySmall,
                    color = esquema.onSurfaceVariant
                )
                OutlinedTextField(
                    value = estado.texto,
                    onValueChange = onCambiar,
                    label = { Text("Indicaciones") },
                    minLines = 3,
                    supportingText = { Text("${estado.texto.trim().length}/1000 (mínimo 10)") },
                    modifier = Modifier.fillMaxWidth()
                )
                estado.error?.let { AvisoUi(texto = it, tipo = TipoAviso.ERROR) }
                Button(
                    onClick = onEnviar,
                    enabled = !estado.enviando && estado.texto.trim().length >= 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (estado.enviando) "Enviando..." else "Enviar contrarreferencia al CMI")
                }
            }
        }
    }
}
