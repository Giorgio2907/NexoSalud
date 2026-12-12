package pe.edu.unmsm.nexosalud.ui.screens.recibidas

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaResponse
import pe.edu.unmsm.nexosalud.model.Carga
import pe.edu.unmsm.nexosalud.model.RecibidasViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.EstadoVacio
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaEstadoAutorizacion
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaEstadoReferencia
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.fechaLegible

// Pantalla con la lista de referencias recibidas por el hospital
@Composable
fun RecibidasScreen(viewModel: RecibidasViewModel, onAbrir: (Int) -> Unit) {
    val esquema = MaterialTheme.colorScheme
    val estado by viewModel.lista.collectAsState()

    LaunchedEffect(Unit) { viewModel.cargar() }

    val cantidad = when (val actual = estado) {
        is Carga.Listo -> actual.datos.size
        else -> null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Referencias recibidas",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (cantidad != null) {
                    Etiqueta(
                        texto = "$cantidad",
                        fondo = esquema.primaryContainer,
                        contenido = esquema.onPrimaryContainer
                    )
                }
                TextButton(
                    onClick = viewModel::cargar,
                    enabled = estado !is Carga.Cargando
                ) { Text("Actualizar") }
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

            is Carga.Fallo -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AvisoUi(texto = actual.mensaje, tipo = TipoAviso.ERROR)
                    // Con la sesión vencida, reintentar no sirve: hay que volver a ingresar
                    if (!actual.sesionVencida) {
                        OutlinedButton(
                            onClick = viewModel::cargar,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Reintentar") }
                    }
                }
            }

            is Carga.Listo -> {
                if (actual.datos.isEmpty()) {
                    item {
                        EstadoVacio(
                            icono = Icons.Default.Inbox,
                            texto = "Aún no se recibieron referencias"
                        )
                    }
                }
                items(actual.datos, key = { "recibida-${it.id}" }) { referencia ->
                    TarjetaRecibida(referencia, onClick = { onAbrir(referencia.id) })
                }
            }
        }
    }
}

// Tarjeta de una referencia recibida
@Composable
private fun TarjetaRecibida(referencia: ReferenciaResponse, onClick: () -> Unit) {
    val esquema = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    referencia.codigoPaciente,
                    style = MaterialTheme.typography.titleMedium,
                    color = esquema.primary,
                    modifier = Modifier.weight(1f)
                )
                EtiquetaEstadoReferencia(referencia.estado)
            }
            Text(referencia.especialidad, style = MaterialTheme.typography.bodyLarge)
            Text("Origen: ${referencia.origen}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Recibida: ${fechaLegible(referencia.fechaRecepcion)}",
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
            if (referencia.autorizacionEstado.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EtiquetaEstadoAutorizacion(referencia.autorizacionEstado)
                    Text(
                        "hasta ${fechaLegible(referencia.autorizacionHasta)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = esquema.onSurfaceVariant
                    )
                }
            }
        }
    }
}
