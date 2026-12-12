package pe.edu.unmsm.nexosalud.ui.screens.catalogo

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
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.model.DiagnosticoViewModel
import pe.edu.unmsm.nexosalud.ui.components.EstadoVacio
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta

// Pantalla con el catálogo CIE-10 y su buscador
@Composable
fun CatalogoScreen(viewModel: DiagnosticoViewModel) {
    val diagnosticos by viewModel.diagnosticos.collectAsState()
    var busqueda by rememberSaveable { mutableStateOf("") }

    val filtrados = remember(diagnosticos, busqueda) {
        val q = busqueda.trim()
        if (q.isEmpty()) diagnosticos
        else diagnosticos.filter {
            it.codigo.contains(q, ignoreCase = true) ||
                    it.descripcion.contains(q, ignoreCase = true)
        }
    }
    val noPertinentes = diagnosticos.count { it.noPertinente }
    val esquema = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Etiqueta(
                    texto = "${diagnosticos.size} diagnósticos",
                    fondo = esquema.primaryContainer,
                    contenido = esquema.onPrimaryContainer
                )
                Etiqueta(
                    texto = "$noPertinentes no pertinentes",
                    fondo = esquema.tertiaryContainer,
                    contenido = esquema.onTertiaryContainer
                )
            }
        }

        item {
            OutlinedTextField(
                value = busqueda,
                onValueChange = { busqueda = it },
                label = { Text("Buscar por código o nombre") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtrados.isEmpty()) {
            item {
                EstadoVacio(
                    icono = Icons.Default.Search,
                    texto = "Ningún diagnóstico coincide con la búsqueda"
                )
            }
        }

        items(filtrados, key = { it.codigo }) { diagnostico ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = esquema.surface),
                border = BorderStroke(1.dp, esquema.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = diagnostico.codigo,
                            style = MaterialTheme.typography.titleMedium,
                            color = esquema.primary
                        )
                        if (diagnostico.noPertinente) {
                            Etiqueta(
                                texto = "No pertinente",
                                fondo = esquema.tertiaryContainer,
                                contenido = esquema.onTertiaryContainer
                            )
                        }
                    }
                    Text(
                        text = diagnostico.descripcion,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}