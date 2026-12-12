package pe.edu.unmsm.nexosalud.ui.screens.inicio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.model.ReferenciaViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso

// Tarjeta para configurar y probar la dirección del servidor
@Composable
fun TarjetaServidor(viewModel: ReferenciaViewModel) {
    val esquema = MaterialTheme.colorScheme
    val hospitales by viewModel.hospitales.collectAsState()
    val estado by viewModel.estadoServidor.collectAsState()
    val probando by viewModel.probando.collectAsState()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Hospital de referencia", style = MaterialTheme.typography.titleMedium)

            if (hospitales.isEmpty()) {
                Text(
                    "No hay hospitales registrados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = esquema.onSurfaceVariant
                )
            }

            hospitales.forEach { hospital ->
                var direccion by rememberSaveable(hospital.id, hospital.urlApi) {
                    mutableStateOf(hospital.urlApi)
                }
                Text(hospital.nombre, style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = direccion,
                    onValueChange = {
                        direccion = it
                        viewModel.limpiarEstadoServidor()
                    },
                    label = { Text("Dirección del servidor") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.guardarDireccion(hospital.id, direccion) },
                        enabled = direccion.isNotBlank() &&
                            direccion.trim().trimEnd('/') != hospital.urlApi
                    ) { Text("Guardar") }
                    OutlinedButton(
                        onClick = { viewModel.probarConexion(direccion) },
                        enabled = !probando && direccion.isNotBlank()
                    ) { Text(if (probando) "Probando..." else "Probar conexión") }
                }
            }

            estado?.let {
                AvisoUi(
                    texto = it.texto,
                    tipo = if (it.esError) TipoAviso.ERROR else TipoAviso.EXITO
                )
            }

            Text(
                "Emulador: http://127.0.0.1:8080 con el túnel adb reverse tcp:8080 tcp:8080 " +
                    "(sin el túnel, http://10.0.2.2:8080). Teléfono: la IP de la laptop, " +
                    "por ejemplo http://192.168.1.10:8080",
                style = MaterialTheme.typography.bodySmall,
                color = esquema.onSurfaceVariant
            )
        }
    }
}
