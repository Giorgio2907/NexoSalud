package pe.edu.unmsm.nexosalud.ui.screens.autorizacion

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.repository.ReglasAutorizacion
import pe.edu.unmsm.nexosalud.model.AutorizacionViewModel
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.fechaLegible
import java.time.LocalDateTime

// Pantalla para registrar una autorización del paciente
@Composable
fun NuevaAutorizacionScreen(
    idPaciente: Int,
    autorizacionViewModel: AutorizacionViewModel,
    pacienteViewModel: PacienteViewModel,
    onGuardado: () -> Unit,
    onCancelar: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme
    val hospitales by autorizacionViewModel.hospitales.collectAsState()
    val borrador by autorizacionViewModel.borrador.collectAsState()
    val mensaje by autorizacionViewModel.mensaje.collectAsState()
    val guardando by autorizacionViewModel.guardando.collectAsState()

    val flujoPaciente = remember(idPaciente) { pacienteViewModel.listarPorId(idPaciente) }
    val paciente by flujoPaciente.collectAsState(initial = emptyList())

    // Si hay un solo hospital, queda elegido por defecto
    val destino = borrador.idHospital ?: hospitales.singleOrNull()?.id

    val vencimiento = remember(borrador.dias) {
        borrador.dias?.let { dias ->
            fechaLegible(
                ReglasAutorizacion.aIso(ReglasAutorizacion.fechaFin(LocalDateTime.now(), dias))
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Nueva autorización", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Paciente: ${paciente.firstOrNull()?.codigoAnonimo ?: "..."}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = esquema.onSurfaceVariant
                )
            }
        }

        // ----- Establecimiento autorizado -----
        item {
            TarjetaSeccion {
                Text("Hospital autorizado", style = MaterialTheme.typography.titleMedium)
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
                        onClick = { autorizacionViewModel.elegirHospital(hospital.id) },
                        label = { Text(hospital.nombre) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // ----- Duración -----
        item {
            TarjetaSeccion {
                Text("Duración", style = MaterialTheme.typography.titleMedium)
                ReglasAutorizacion.DURACIONES_DIAS.chunked(2).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fila.forEach { dias ->
                            FilterChip(
                                selected = borrador.dias == dias,
                                onClick = { autorizacionViewModel.elegirDuracion(dias) },
                                label = { Text("$dias días") }
                            )
                        }
                    }
                }
                Text(
                    text = vencimiento?.let { "Vence el $it" }
                        ?: "Elija por cuántos días rige la autorización",
                    style = MaterialTheme.typography.bodySmall,
                    color = esquema.onSurfaceVariant
                )
            }
        }

        // ----- Consentimiento -----
        item {
            TarjetaSeccion {
                Text("Consentimiento del paciente", style = MaterialTheme.typography.titleMedium)
                AvisoUi(
                    texto = "Permite que el hospital elegido consulte el resumen clínico de este " +
                        "paciente hasta la fecha indicada. Se puede revocar en cualquier momento",
                    tipo = TipoAviso.INFO
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            autorizacionViewModel.marcarConsentimiento(!borrador.consentimiento)
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = borrador.consentimiento,
                        onCheckedChange = autorizacionViewModel::marcarConsentimiento
                    )
                    Text(
                        "Confirmo que el paciente otorgó esta autorización",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ----- Registrar -----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                mensaje?.takeIf { it.esError }?.let {
                    AvisoUi(texto = it.texto, tipo = TipoAviso.ERROR)
                }
                Button(
                    onClick = { autorizacionViewModel.guardar(idPaciente, onGuardado) },
                    enabled = destino != null && borrador.dias != null &&
                        borrador.consentimiento && !guardando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) { Text(if (guardando) "Guardando..." else "Registrar autorización") }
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
