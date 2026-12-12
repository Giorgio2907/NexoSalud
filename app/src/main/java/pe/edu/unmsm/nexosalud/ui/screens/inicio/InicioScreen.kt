package pe.edu.unmsm.nexosalud.ui.screens.inicio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.repository.EstadoSesionServidor
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import pe.edu.unmsm.nexosalud.model.ReferenciaViewModel
import pe.edu.unmsm.nexosalud.model.ImportacionViewModel
import pe.edu.unmsm.nexosalud.model.SegundoPlanoViewModel
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta

// Pantalla de inicio con las tarjetas según el rol del usuario
@Composable
fun InicioScreen(
    sesion: Sesion,
    estadoServidor: EstadoSesionServidor,
    referenciaViewModel: ReferenciaViewModel,
    importacionViewModel: ImportacionViewModel,
    segundoPlanoViewModel: SegundoPlanoViewModel,
    onAbrirCatalogo: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = esquema.surface),
            border = BorderStroke(1.dp, esquema.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(esquema.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = esquema.onPrimaryContainer
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Bienvenido",
                        style = MaterialTheme.typography.labelMedium,
                        color = esquema.onSurfaceVariant
                    )
                    Text(sesion.nombreUsuario, style = MaterialTheme.typography.titleLarge)
                    Etiqueta(
                        texto = sesion.nombreEstablecimiento,
                        fondo = esquema.primaryContainer,
                        contenido = esquema.onPrimaryContainer
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = esquema.surface),
            border = BorderStroke(1.dp, esquema.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Su perfil", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (sesion.esCmi)
                        "Personal del CMI: registra pacientes, resúmenes clínicos y referencias, y los envía al hospital"
                    else
                        "Personal del hospital: recibe referencias, consulta el resumen clínico y registra la contrarreferencia",
                    style = MaterialTheme.typography.bodyMedium,
                    color = esquema.onSurfaceVariant
                )
            }
        }

        EstadoServidorAviso(estadoServidor)

        if (sesion.esCmi) {
            TarjetaServidor(referenciaViewModel)

            TarjetaValidacion(importacionViewModel)

            TarjetaSegundoPlano(segundoPlanoViewModel)

            // Con la pestaña Panel, el catálogo del CMI se abre desde aquí
            OutlinedButton(
                onClick = onAbrirCatalogo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Description, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Catálogo CIE-10")
            }
        }

        OutlinedButton(
            onClick = onCerrarSesion,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Cerrar sesión")
        }
    }
}

// Aviso con el estado de la sesión en el servidor
@Composable
private fun EstadoServidorAviso(estado: EstadoSesionServidor) {
    val ahora = System.currentTimeMillis() / 1000
    val (texto, tipo) = when (estado) {
        EstadoSesionServidor.Ninguna ->
            "Sin sesión con el servidor" to TipoAviso.INFO

        EstadoSesionServidor.Abriendo ->
            "Abriendo sesión con el servidor..." to TipoAviso.INFO

        is EstadoSesionServidor.Activa ->
            if (ahora < estado.hastaEpoch) {
                val hora = Instant.ofEpochSecond(estado.hastaEpoch)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("HH:mm"))
                "Sesión iniciada con el servidor hasta las $hora" to TipoAviso.EXITO
            } else {
                "La sesión con el servidor venció: cierre sesión y vuelva a ingresar" to TipoAviso.ERROR
            }

        is EstadoSesionServidor.Fallida ->
            "${estado.motivo}. Cierre sesión y vuelva a ingresar cuando el servidor esté " +
                "disponible" to TipoAviso.ERROR
    }
    AvisoUi(texto = texto, tipo = tipo)
}
