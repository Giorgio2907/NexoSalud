package pe.edu.unmsm.nexosalud.ui.screens.auditoria

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.nombreAccionAuditoria
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaVista
import pe.edu.unmsm.nexosalud.model.AuditoriaViewModel
import pe.edu.unmsm.nexosalud.model.Carga
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.EstadoVacio
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.fechaLegible

// RF12: consulta y filtra el registro de auditoría
@Composable
fun AuditoriaScreen(sesion: Sesion, viewModel: AuditoriaViewModel) {
    val filtro by viewModel.filtro.collectAsState()
    val estado by viewModel.registros.collectAsState()

    LaunchedEffect(Unit) { viewModel.buscar() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Registro de auditoría", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (sesion.esCmi) "Acciones registradas en este CMI"
                    else "Accesos registrados en el servidor del hospital",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = filtro.dia,
                    onValueChange = viewModel::cambiarDia,
                    label = { Text("Día (AAAA-MM-DD)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = filtro.usuario,
                        onValueChange = viewModel::cambiarUsuario,
                        label = { Text("Usuario") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = filtro.paciente,
                        onValueChange = viewModel::cambiarPaciente,
                        label = { Text("Paciente") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = filtro.resultado == null,
                        onClick = { viewModel.cambiarResultado(null) },
                        label = { Text("Todos") }
                    )
                    FilterChip(
                        selected = filtro.resultado == ResultadoAuditoria.PERMITIDO,
                        onClick = { viewModel.cambiarResultado(ResultadoAuditoria.PERMITIDO) },
                        label = { Text("Permitidos") }
                    )
                    FilterChip(
                        selected = filtro.resultado == ResultadoAuditoria.DENEGADO,
                        onClick = { viewModel.cambiarResultado(ResultadoAuditoria.DENEGADO) },
                        label = { Text("Denegados") }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = viewModel::buscar, modifier = Modifier.weight(1f)) {
                        Text("Buscar")
                    }
                    OutlinedButton(onClick = viewModel::limpiarFiltros, modifier = Modifier.weight(1f)) {
                        Text("Limpiar")
                    }
                }
            }
        }

        when (val actual = estado) {
            Carga.Cargando -> item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
            }

            is Carga.Fallo -> item { AvisoUi(texto = actual.mensaje, tipo = TipoAviso.ERROR) }

            is Carga.Listo -> {
                if (actual.datos.isEmpty()) {
                    item {
                        EstadoVacio(
                            icono = Icons.Default.History,
                            texto = "No hay registros con esos filtros"
                        )
                    }
                } else {
                    item {
                        Text(
                            "${actual.datos.size} registros",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(actual.datos, key = { it.clave }) { registro -> TarjetaAuditoria(registro) }
            }
        }
    }
}

// Tarjeta de un registro de auditoría
@Composable
private fun TarjetaAuditoria(registro: AuditoriaVista) {
    val esquema = MaterialTheme.colorScheme
    val denegado = registro.resultado == ResultadoAuditoria.DENEGADO
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    nombreAccionAuditoria(registro.accion),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Etiqueta(
                    texto = if (denegado) "Denegado" else "Permitido",
                    fondo = if (denegado) esquema.errorContainer else esquema.tertiaryContainer,
                    contenido = if (denegado) esquema.onErrorContainer else esquema.onTertiaryContainer
                )
            }
            Text(
                registro.usuario + (registro.paciente?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodyMedium
            )
            registro.detalle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = esquema.onSurfaceVariant)
            }
            Text(
                fechaLegible(registro.fechaHora),
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
        }
    }
}
