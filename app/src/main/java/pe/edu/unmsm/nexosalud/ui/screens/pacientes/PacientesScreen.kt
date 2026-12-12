package pe.edu.unmsm.nexosalud.ui.screens.pacientes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.EstadoVacio
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Pantalla con la lista de pacientes y el registro de uno nuevo
@Composable
fun PacientesScreen(viewModel: PacienteViewModel, onAbrirDetalle: (Int) -> Unit) {
    val pacientes by viewModel.pacientes.collectAsState()
    val mensaje by viewModel.mensaje.collectAsState()

    var codigo by rememberSaveable { mutableStateOf("") }
    var busqueda by rememberSaveable { mutableStateOf("") }

    val filtrados = remember(pacientes, busqueda) {
        if (busqueda.isBlank()) pacientes
        else pacientes.filter {
            it.codigoAnonimo.contains(busqueda.trim(), ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Registrar paciente", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = codigo,
                        onValueChange = {
                            codigo = it.take(20).uppercase()
                            viewModel.mensajeMostrado()
                        },
                        label = { Text("Código anonimizado") },
                        supportingText = { Text("Solo el código. No escriba nombres ni DNI") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { viewModel.registrar(codigo) { codigo = "" } },
                        enabled = codigo.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Registrar")
                    }

                    mensaje?.let {
                        AvisoUi(
                            texto = it.texto,
                            tipo = if (it.esError) TipoAviso.ERROR else TipoAviso.EXITO
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Pacientes registrados", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    label = { Text("Buscar por código") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Mostrando ${filtrados.size} de ${pacientes.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (filtrados.isEmpty()) {
            item {
                EstadoVacio(
                    icono = Icons.Default.Person,
                    texto = if (busqueda.isBlank()) "Aún no hay pacientes registrados"
                    else "Ningún paciente coincide con la búsqueda"
                )
            }
        }

        items(filtrados, key = { it.id }) { paciente ->
            FilaPaciente(paciente = paciente, onClick = { onAbrirDetalle(paciente.id) })
        }
    }
}

// Fila de la lista con el código y la fecha del paciente
@Composable
private fun FilaPaciente(paciente: PacienteEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(paciente.codigoAnonimo, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Registrado: ${fechaLegible(paciente.fechaRegistro)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Ver detalle",
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}

// Convierte una fecha ISO al formato dd/MM/yyyy HH:mm
fun fechaLegible(iso: String): String =
    try {
        LocalDateTime.parse(iso).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
    } catch (e: Exception) {
        iso
    }