package pe.edu.unmsm.nexosalud.ui.screens.pacientes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.model.PacienteViewModel

@Composable
fun DetallePacienteScreen(
    idPaciente: Int,
    viewModel: PacienteViewModel,
    onVolver: () -> Unit
) {
    val flujo = remember(idPaciente) { viewModel.listarPorId(idPaciente) }
    val resultado by flujo.collectAsState(initial = null)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val lista = resultado
        when {
            lista == null -> Text("Cargando...")

            lista.isEmpty() -> {
                Text(
                    "Este paciente no existe.",
                    color = MaterialTheme.colorScheme.error
                )
            }

            else -> {
                val paciente = lista[0]
                Text("Paciente", style = MaterialTheme.typography.headlineMedium)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Código anonimizado", style = MaterialTheme.typography.labelMedium)
                        Text(
                            paciente.codigoAnonimo,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            "Fecha de registro",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        Text(fechaLegible(paciente.fechaRegistro))
                    }
                }

                Text(
                    "Resumen clínico",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 20.dp)
                )
                Text("Aún no hay resúmenes. Se registrarán en el Sprint 2.")
            }
        }

        Button(
            onClick = onVolver,
            modifier = Modifier.padding(top = 20.dp)
        ) {
            Text("Volver a la lista")
        }
    }
}